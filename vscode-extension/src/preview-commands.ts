/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';
import {promises as fs} from 'fs';
import {IdeModel, resolveIdeModel, watchModel} from './ide-model';
import {checkOutput, CompilationError, observeOutputs} from './output-observer';
import {isJavaFile, isWorkspaceFile, sourceClassName} from './preview-editor';
import {configurationClassPath, configPath, discoverMainWindowCandidates, readPreviewConfiguration,
    PreviewConfiguration, writePreviewConfiguration} from './preview-config';
import {ConfigurationSnapshot, launcherArguments, readSnapshot, watchConfiguration} from './preview-config-watch';
import {sdkChanged} from './preview-sdk';
import {PreviewWorker} from './preview-worker';
import {reservePreviewGroup} from './preview-group';
import {PreviewView} from './preview-view';
import {Kind} from './preview-wire';

const message = (e: unknown) => e instanceof Error ? e.message : String(e);
const settings = (uri: vscode.Uri) => vscode.workspace.getConfiguration('totalcross.livePreview', uri);

function device(uri: vscode.Uri): number[] {
    const cfg = settings(uri);
    let width = cfg.get<number>('width', 360), height = cfg.get<number>('height', 592);
    if ((width > height) !== (cfg.get<string>('orientation', 'portrait') === 'landscape')) [width, height] = [height, width];
    return [width, height, cfg.get<number>('density', 1)];
}

function component(doc?: vscode.TextDocument): string | undefined {
    if (!doc || !isJavaFile(doc.fileName) || !/\bextends\s+[\w$.]+/.test(doc.getText())) return;
    return sourceClassName(doc.getText(), doc.fileName);
}

/** Never dispatch arbitrary workbench commands from a webview. */
export function previewAction(action: unknown): string | undefined {
    switch (action) {
        case 'showProblems': return 'workbench.action.problems.focus';
        case 'extension.previewOpenConfig':
        case 'extension.previewSelectMainWindow':
        case 'extension.previewDiagnostics': return action;
    }
}

/** A panel owns its watchers and processes. Only the latest intent may publish. */
class Session {
    private readonly view: PreviewView;
    private readonly listeners: vscode.Disposable[] = [];
    private observer?: vscode.Disposable;
    private model?: IdeModel;
    private current?: PreviewWorker;
    private currentModel?: IdeModel;
    private candidate?: PreviewWorker;
    private main = '';
    private target = '';
    private revision = 0;
    private presented = 0;
    private args: string[] = [];
    private running?: Promise<void>;
    private queued?: () => Promise<void>;
    private closed = false;
    private building = false;
    private refreshModel = true;
    private mode = 'auto';
    private configurationKey?: string;
    private awaitingRefresh = false;
    private readonly retiring = new Set<Promise<void>>();

    private stopWorker(worker?: PreviewWorker): void {
        if (!worker) return;
        const done = worker.stop();
        this.retiring.add(done);
        void done.finally(() => this.retiring.delete(done));
    }

    constructor(readonly folder: vscode.WorkspaceFolder, readonly panel: vscode.WebviewPanel,
                private readonly jar: string, private readonly log: vscode.OutputChannel) {
        this.view = new PreviewView(panel, m => {
            if (m.command === 'refresh') void this.refresh(undefined, false, true);
            if (m.command === 'build') void this.build();
            if (m.command === 'pointer') this.current?.control(Kind.Pointer, m.values);
            if (m.command === 'key') this.current?.control(Kind.Key, m.values);
            const command = previewAction(m.command);
            if (command) void vscode.commands.executeCommand(command).then(undefined, error => {
                if (this.closed) return;
                const hint = m.command === 'showProblems' ? ' Open View → Problems manually.' : '';
                void vscode.window.showErrorMessage('TotalCross Preview: ' + message(error) + hint);
            });
        });
        this.listeners.push(vscode.window.onDidChangeActiveTextEditor(editor => {
            if (!editor || !this.model?.sources.some(root => isWorkspaceFile(editor.document.fileName, root))) return;
            const target = component(editor.document);
            if (target && target !== this.target) void this.refresh(target);
        }), watchConfiguration(folder, snapshot => this.configurationChanged(snapshot)), watchModel(folder, () => {
            this.refreshModel = true;
            if (this.model || !this.running) void this.refresh();
        }));
    }

    private note(text: string, problem?: 'compilation' | 'reload'): void {
        if (this.closed) return;
        this.log.appendLine(text);
        this.view.note(text, problem);
    }

    private retire(): void {
        this.model = undefined;
        this.currentModel = undefined;
        this.refreshModel = true;
        void this.candidate?.stop();
        this.stopWorker(this.current);
        this.current = undefined;
    }

    private configurationChanged(snapshot: ConfigurationSnapshot): void {
        if (this.closed || snapshot.key === this.configurationKey) return;
        this.configurationKey = snapshot.key;
        this.retire();
        this.queued = undefined;
        this.awaitingRefresh = settings(this.folder.uri).get('compilationMode') === 'manual';
        if ('error' in snapshot || this.awaitingRefresh) {
            this.observer?.dispose();
            this.view.begin(++this.revision, this.folder.uri.toString(), this.target);
            this.note('error' in snapshot ? snapshot.error : 'Configuration changed. Use Refresh to apply it.', 'reload');
        } else {
            void this.refresh();
        }
    }

    private async discover(config: PreviewConfiguration, id: number): Promise<void> {
        const root = this.folder.uri.fsPath;
        const editor = vscode.window.activeTextEditor?.document;
        const active = editor && isWorkspaceFile(editor.fileName, root) && isJavaFile(editor.fileName) ? editor : undefined;
        const candidates = !config.mainWindow || !active ? await discoverMainWindowCandidates(root) : [];
        if (this.revision !== id) return;
        const preferred = candidates.filter(c => c.preferred);
        const main = config.mainWindow || candidates.find(c => c.className === component(active))?.className ||
            (preferred.length === 1 ? preferred[0] : candidates.length === 1 ? candidates[0] : undefined)?.className;
        if (!main) throw Error('Use TotalCross: Select Preview MainWindow or set mainWindow in totalcross-preview.json.');
        const source = active?.uri ?? vscode.Uri.file(candidates.find(c => c.className === main)?.file ?? root);
        const model = await resolveIdeModel(source, configurationClassPath(config, root));
        if (this.revision !== id) return;
        if (!model.outputs.length) throw Error(model.reason || 'No Java output folder found.');
        if (model.sdk) this.log.appendLine('Using TotalCross SDK ' + model.sdk.version + ' from ' + model.sdk.file);
        this.mode = settings(this.folder.uri).get<string>('compilationMode', 'auto');
        this.model = model;
        if (this.main && this.target === this.main) this.target = main;
        this.main = main;
        this.args = config.launcherArgs;
        // Java import can outlive the editor that requested the first frame.
        // Reconcile changes that arrived before source roots were known.
        const latest = vscode.window.activeTextEditor?.document;
        if (latest && latest !== editor && model.sources.some(dir => isWorkspaceFile(latest.fileName, dir))) {
            this.target = component(latest) || this.target;
        }
        this.target ||= component(active) || main;
        this.observer?.dispose();
        if (this.mode !== 'manual') {
            this.observer = observeOutputs(model, replaceRuntime => {
                if (!replaceRuntime && this.model !== model) return;
                if (replaceRuntime) this.refreshModel = true;
                if (!this.building) void this.refresh();
            },
                (text, failure) => { if (this.model === model) this.note(text, failure ? 'compilation' : undefined); },
                () => this.target, () => {
                    if (this.model !== model) return;
                    this.view.begin(++this.revision, this.folder.uri.toString(), this.target);
                    this.note('Waiting for compiled output…');
                });
        }
        this.log.appendLine('Java model ready. Outputs ' + model.outputs.join(', '));
    }

    refresh(target?: string, reset = false, manual = false): Promise<void> {
        if (this.closed) return Promise.resolve();
        if (this.awaitingRefresh && !manual && !reset &&
            settings(this.folder.uri).get('compilationMode') === 'manual') return Promise.resolve();
        this.awaitingRefresh = false;
        if (target) this.target = target;
        if (reset || (manual && this.mode === 'manual')) this.refreshModel = true;
        const id = ++this.revision;
        this.view.begin(id, this.folder.uri.toString(), this.target, manual);
        this.queued = async () => {
            try {
                let replace = this.refreshModel || !this.model;
                try {
                    // Explicit Refresh must work even if the file event was missed.
                    if (!replace && this.model?.sdk) replace = await sdkChanged(this.model.sdk);
                    if (id !== this.revision) return;
                    if (manual || replace) {
                        const snapshot = await readSnapshot(this.folder.uri.fsPath);
                        if (id !== this.revision) return;
                        if (snapshot.key !== this.configurationKey) {
                            this.retire();
                            replace = true;
                        }
                        this.configurationKey = snapshot.key;
                        if ('error' in snapshot) throw Error(snapshot.error);
                        if (replace) {
                            this.refreshModel = true;
                            await this.discover(snapshot.config, id);
                            if (id !== this.revision) return;
                            this.refreshModel = false;
                        }
                    }
                } catch (e) {
                    if (id !== this.revision) return;
                    // Keep archive notifications for a missing SDK that is later restored.
                    this.retire();
                    // A JAR can be repaired before the same JSON is saved again.
                    this.configurationKey = undefined;
                    throw e;
                }
                const model = this.model, name = this.target;
                if (!model || this.revision !== id) return;
                this.view.begin(id, this.folder.uri.toString(), name, manual);
                await checkOutput(model, name);
                if (this.revision !== id) return;
                // A failed or superseded replacement leaves the old worker on its old profile.
                if (!replace && this.currentModel === model && this.current?.alive && name !== this.main) {
                    try { await this.current.show(name, id); return; }
                    catch (e) {
                        if (id !== this.revision || !message(e).includes('MAIN_WINDOW:')) throw e;
                        this.main = name;
                    }
                }
                try {
                    await this.replace(model, name, id);
                } catch (e) {
                    // A cold launch may also start on a different MainWindow.
                    if (id !== this.revision || name === this.main || !message(e).includes('MAIN_WINDOW:')) throw e;
                    this.main = name;
                    await this.replace(model, name, id);
                }
            } catch (e) { if (this.revision === id) this.note(message(e), e instanceof CompilationError ? 'compilation' : 'reload'); }
        };
        if (!this.running) this.running = this.drain();
        return this.running;
    }

    private async drain(): Promise<void> {
        try {
            while (this.queued && !this.closed) {
                const action = this.queued;
                this.queued = undefined;
                await action();
            }
        } finally { this.running = undefined; }
    }

    private async replace(model: IdeModel, name: string, id: number): Promise<void> {
        const main = this.main;
        await checkOutput(model, main);
        if (id !== this.revision) return;
        const candidate = this.candidate = new PreviewWorker((frame, generation) => {
            if (generation !== this.revision || this.closed) return;
            if (candidate !== this.current && candidate !== this.candidate) return;
            this.view.offer(frame, generation, profile);
            if (this.presented !== generation) {
                this.presented = generation;
                const help = this.mode === 'manual' ? 'Manual · build and refresh' :
                    this.mode === 'continuous' ? 'Following external builds' : model.reason;
                this.view.note([this.target, help].filter(Boolean).join(' · '));
            }
        }, detail => this.log.appendLine(detail));
        const profile = device(this.folder.uri);
        const size = profile[0] + 'x' + profile[1] + 'x32';
        const args = launcherArguments(this.args, size);
        const physicalPixels = Math.ceil(profile[0] * profile[2]) * Math.ceil(profile[1] * profile[2]);
        if (!Number.isSafeInteger(physicalPixels) || physicalPixels <= 0 || physicalPixels > (32 * 1024 * 1024 - 24) / 4) {
            this.candidate = undefined;
            throw Error('This viewport exceeds the 32 MiB frame limit. Reduce dimensions or density.');
        }
        try {
            await candidate.start(this.jar, model, settings(this.folder.uri).get<string[]>('jvmArgs', []),
                main, args, main === name ? id : 0, profile);
            if (this.revision !== id) return;
            if (main !== name) await candidate.show(name, id);
            if (this.revision !== id) return;
            const old = this.current;
            this.current = candidate;
            this.currentModel = model;
            this.stopWorker(old);
        } finally {
            if (candidate !== this.current) await candidate.stop();
            if (this.candidate === candidate) this.candidate = undefined;
        }
    }

    async build(): Promise<void> {
        if (this.building || this.closed) return;
        this.building = true;
        const request = this.revision;
        this.note('Building with Java…');
        try {
            const result = await vscode.commands.executeCommand<number>('java.project.build', this.folder.uri, true);
            if (result !== 1) throw Error('Java build failed or was cancelled. Check Problems and build again.');
            if (request === this.revision) await this.refresh(undefined, false, true);
        } catch (e) { if (request === this.revision) {
            this.view.begin(++this.revision, this.folder.uri.toString(), this.target);
            this.note(message(e), 'compilation');
        } }
        finally { this.building = false; }
    }

    async close(): Promise<void> {
        this.closed = true;
        this.revision++;
        this.queued = undefined;
        this.observer?.dispose();
        this.listeners.forEach(d => d.dispose());
        this.view.dispose();
        await Promise.all([this.current?.stop(), this.candidate?.stop(), ...this.retiring]);
    }
}

export class PreviewManager {
    private session?: Session;
    private closing = Promise.resolve();
    private launch = 0;
    constructor(private readonly jar: string, private readonly log: vscode.OutputChannel) {}

    private async folder(): Promise<vscode.WorkspaceFolder | undefined> {
        const active = vscode.window.activeTextEditor;
        const folders = vscode.workspace.workspaceFolders ?? [];
        return (active && vscode.workspace.getWorkspaceFolder(active.document.uri)) ||
            (folders.length === 1 ? folders[0] : await vscode.window.showWorkspaceFolderPick());
    }

    async start(panel?: vscode.WebviewPanel, state?: {workspace?: string; presentation?: {className?: string}}): Promise<void> {
        if (!vscode.workspace.isTrusted) { panel?.dispose(); throw Error('Preview requires a trusted project.'); }
        const folder = state?.workspace ? vscode.workspace.getWorkspaceFolder(vscode.Uri.parse(state.workspace)) : await this.folder();
        if (!folder) { panel?.dispose(); return; }
        if (!panel && this.session?.folder.uri.toString() === folder.uri.toString()) {
            this.session.panel.reveal(undefined, true);
            return this.session.refresh(component(vscode.window.activeTextEditor?.document));
        }
        const stop = this.stop();
        const launch = this.launch;
        await stop;
        if (launch !== this.launch) { panel?.dispose(); return; }
        // Restored groups already carry the user's native lock state.
        if (!panel) {
            const previous = vscode.window.tabGroups.all.map(g => g.viewColumn);
            panel = vscode.window.createWebviewPanel('totalcrossPreview', 'TotalCross Live Preview',
                {viewColumn: vscode.ViewColumn.Beside, preserveFocus: true}, {retainContextWhenHidden: true});
            const reservation = reservePreviewGroup(panel, previous, this.log);
            panel.onDidDispose(() => reservation.dispose());
        }
        const session = this.session = new Session(folder, panel, this.jar, this.log);
        void vscode.commands.executeCommand('setContext', 'totalcross.previewActive', true);
        panel.onDidDispose(() => { if (session === this.session) void this.stop(false); });
        await session.refresh(state?.presentation?.className);
    }

    stop(dispose = true): Promise<void> {
        this.launch++;
        const session = this.session;
        if (session) {
            this.session = undefined;
            void vscode.commands.executeCommand('setContext', 'totalcross.previewActive', false);
            this.closing = session.close();
            if (dispose) session.panel.dispose();
        }
        return this.closing;
    }

    refresh(): Promise<void> { return this.session?.refresh(undefined, false, true) ?? this.start(); }
    async build(): Promise<void> { if (!this.session) await this.start(); await this.session?.build(); }

    async configure(select: boolean): Promise<void> {
        const folder = this.session?.folder ?? await this.folder();
        if (!folder) return;
        const file = configPath(folder.uri.fsPath);
        const config = await readPreviewConfiguration(file);
        if (select) {
            const names = (await discoverMainWindowCandidates(folder.uri.fsPath)).map(c => c.className);
            const name = await vscode.window.showQuickPick(names, {title: 'Select the TotalCross Preview MainWindow'});
            if (!name) return;
            config.mainWindow = name;
            await writePreviewConfiguration(file, config);
            if (this.session?.folder.uri.toString() === folder.uri.toString()) await this.session.refresh(name, true);
        } else {
            if (!await fs.stat(file).catch(() => undefined)) await writePreviewConfiguration(file, config);
            await vscode.window.showTextDocument(await vscode.workspace.openTextDocument(file));
        }
    }

    get sessionRoot(): string | undefined { return this.session?.folder.uri.fsPath; }
}

export function registerPreviewCommands(context: vscode.ExtensionContext): PreviewManager {
    const log = vscode.window.createOutputChannel('TotalCross Preview');
    const manager = new PreviewManager(context.asAbsolutePath('companion/totalcross-tooling.jar'), log);
    const commands: Record<string, () => unknown> = {
        'extension.preview': () => manager.start(), 'extension.run': () => manager.start(),
        'extension.previewReload': () => manager.refresh(), 'extension.previewStop': () => manager.stop(),
        'extension.previewSelectMainWindow': () => manager.configure(true),
        'extension.previewOpenConfig': () => manager.configure(false),
        'extension.previewDiagnostics': () => log.show(true),
        'totalcross.previewBuild': () => manager.build(), 'totalcross.previewRefresh': () => manager.refresh()
    };
    for (const [name, run] of Object.entries(commands)) context.subscriptions.push(vscode.commands.registerCommand(name, run));
    context.subscriptions.push(log, vscode.window.registerWebviewPanelSerializer('totalcrossPreview', {
        deserializeWebviewPanel: (panel, state) => manager.start(panel, state as Parameters<PreviewManager['start']>[1])
    }), {dispose: () => { void manager.stop(); }});
    return manager;
}
