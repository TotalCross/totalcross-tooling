/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';
import * as path from 'path';
import {promises as fs} from 'fs';
import type {IdeModel} from './ide-model';
import {classFilePath, isWorkspaceFile, sourceClassName} from './preview-editor';

const pause = (ms: number) => new Promise<void>(resolve => setTimeout(resolve, ms));
async function stamp(file: string): Promise<string> {
    try { const s = await fs.stat(file); return [s.ino, s.mtimeMs, s.size].join('/'); }
    catch { return ''; }
}

export async function outputFor(model: IdeModel, name: string): Promise<string | undefined> {
    for (const root of model.outputs) {
        const file = classFilePath(name, root);
        if (await stamp(file)) return file;
    }
    return undefined;
}

export class CompilationError extends Error {}

export async function checkOutput(model: IdeModel, name: string): Promise<void> {
    const file = await outputFor(model, name);
    if (!file) throw Error('Waiting for ' + name + '. Compile the project and refresh.');
    const data = await fs.readFile(file);
    if (data.length < 10 || data.readUInt32BE() !== 0xcafebabe || data.includes('Unresolved compilation problem')) {
        throw new CompilationError('Invalid or incomplete output for ' + name + '. Fix Java errors and rebuild.');
    }
    for (const [uri, list] of vscode.languages.getDiagnostics()) {
        if (!list.some(d => d.severity === vscode.DiagnosticSeverity.Error)) continue;
        const root = model.sources.find(r => isWorkspaceFile(uri.fsPath, r));
        if (!root || !uri.fsPath.endsWith('.java')) continue;
        const type = path.relative(root, uri.fsPath).slice(0, -5).split(path.sep).join('/');
        if (type === name.replace(/\./g, '/') || data.includes(type)) throw new CompilationError('Fix errors in ' + path.basename(uri.fsPath));
    }
}

/** Watch unsolicited output and briefly sample only saved types, even under watcher exclusions. */
export function observeOutputs(model: IdeModel, changed: (replaceRuntime: boolean) => void, report: (message: string, failure?: boolean) => void,
                               selected: () => string | undefined, invalidate: () => void): vscode.Disposable {
    const subscriptions: vscode.Disposable[] = [];
    const pending = new Map<string, number>();
    const seen = new Map<string, string>();
    const changes = new Set<string>();
    let disposed = false, ticket = 0;
    const roots = [...new Set([...model.outputs, ...model.resources])];
    async function reconcile(epoch: number) {
        const started = Date.now();
        // JDT commonly writes 0.5–0.8 seconds after a save. Keep targeted checks
        // responsive through that interval, then back off. No timer remains at idle.
        const delays = pending.size ? [...Array<number>(220).fill(5), 24, 48, 96, 160, 320, 640, 1000]
            : [5, 12, 24, 48, 96, 160, 320];
        for (const delay of delays) {
            await pause(delay);
            if (disposed || epoch !== ticket) return;
            let waiting = false;
            for (const [name, saved] of pending) {
                const file = await outputFor(model, name);
                const stat = file && await fs.stat(file).catch(() => undefined);
                if (!stat || stat.mtimeMs + 1 < saved) { waiting = true; break; }
                changes.add(file);
            }
            if (waiting || disposed || epoch !== ticket) continue;
            const batch = new Set(changes);
            for (const file of changes) {
                if (!file.endsWith('.class')) continue;
                const prefix = path.basename(file, '.class').split('$')[0];
                const dir = path.dirname(file);
                for (const entry of await fs.readdir(dir).catch(() => [] as string[])) {
                    if (entry.startsWith(prefix + '$') && entry.endsWith('.class')) batch.add(path.join(dir, entry));
                }
            }
            const fingerprints = await Promise.all([...batch].map(async file => [file, await stamp(file)] as const));
            if (disposed || epoch !== ticket) return;
            if (!fingerprints.some(([file, value]) => seen.get(file) !== value)) {
                pending.clear(); changes.clear(); return;
            }
            await pause(4);
            if (disposed || epoch !== ticket) return;
            if ((await Promise.all(fingerprints.map(async ([file, value]) => await stamp(file) !== value))).some(Boolean)) continue;
            const name = selected();
            if (!name) return;
            try {
                await checkOutput(model, name);
                const selectedFile = await outputFor(model, name);
                const selectedBytes = selectedFile && await fs.readFile(selectedFile);
                for (const [file, value] of fingerprints) {
                    if (!value || !file.endsWith('.class')) continue;
                    const root = model.outputs.find(dir => isWorkspaceFile(file, dir));
                    if (!root) continue;
                    const changedType = path.relative(root, file).slice(0, -6).split(path.sep).join('/');
                    if (file !== selectedFile && !selectedBytes?.includes(changedType)) continue;
                    const bytes = await fs.readFile(file);
                    if (bytes.length < 10 || bytes.readUInt32BE() !== 0xcafebabe) throw new CompilationError('Incomplete class file');
                    if (bytes.includes('Unresolved compilation problem')) throw new CompilationError('Fix compilation errors in ' + path.basename(file));
                }
            } catch (error) {
                if (disposed || epoch !== ticket) return;
                if (selected() !== name) return;
                report((error as Error).message, true);
                if (Date.now() - started < 1400 && delay < 160) { await pause(50); continue; }
                pending.clear(); changes.clear(); return;
            }
            if (disposed || epoch !== ticket || selected() !== name) return;
            for (const [file, value] of fingerprints) seen.set(file, value);
            const replaceRuntime = fingerprints.some(([file]) => archives.has(file));
            pending.clear(); changes.clear(); changed(replaceRuntime); return;
        }
        if (!disposed && epoch === ticket) {
            pending.clear(); changes.clear();
            report(model.reason || 'Waiting for updated classes. Use Build project if compilation is unavailable.');
        }
    }
    function schedule() {
        const epoch = ++ticket;
        void reconcile(epoch).catch(e => { if (!disposed && epoch === ticket) report(String(e)); });
    }
    subscriptions.push(vscode.workspace.onDidSaveTextDocument(doc => {
        if (!model.sources.some(root => isWorkspaceFile(doc.fileName, root)) || !doc.fileName.endsWith('.java')) return;
        const name = sourceClassName(doc.getText(), doc.fileName);
        if (!name) return;
        invalidate();
        pending.set(name, Date.now());
        schedule();
    }));
    // The session loader owns JARs. A new application loader alone would
    // continue to resolve the old classes after a library is rebuilt.
    const archives = new Set([...model.classpath, ...model.modulepath].filter(file => file.toLowerCase().endsWith('.jar')));
    const jars = vscode.workspace.createFileSystemWatcher('**/*.jar');
    const archiveChanged = (uri: vscode.Uri) => {
        if (!archives.has(uri.fsPath)) return;
        changes.add(uri.fsPath);
        schedule();
    };
    subscriptions.push(jars, jars.onDidCreate(archiveChanged), jars.onDidChange(archiveChanged), jars.onDidDelete(archiveChanged));
    // The SDK is commonly outside the workspace in a local Maven or Gradle cache.
    if (model.sdk && !isWorkspaceFile(model.sdk.file, model.root)) {
        const sdk = vscode.workspace.createFileSystemWatcher(
            new vscode.RelativePattern(vscode.Uri.file(path.dirname(model.sdk.file)), '*'));
        subscriptions.push(sdk, sdk.onDidCreate(archiveChanged), sdk.onDidChange(archiveChanged), sdk.onDidDelete(archiveChanged));
    }
    for (const root of roots) {
        const watcher = vscode.workspace.createFileSystemWatcher(new vscode.RelativePattern(vscode.Uri.file(root), '**/*'));
        const event = (uri: vscode.Uri) => {
            if (!isWorkspaceFile(uri.fsPath, root)) return;
            changes.add(uri.fsPath); schedule();
        };
        subscriptions.push(watcher, watcher.onDidCreate(event), watcher.onDidChange(event), watcher.onDidDelete(event));
    }
    return new vscode.Disposable(() => { disposed = true; ticket++; subscriptions.forEach(d => d.dispose()); });
}
