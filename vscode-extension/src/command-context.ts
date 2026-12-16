/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';
import * as path from 'path';
import {promises as fs} from 'fs';
import {classifyProject} from './migration/project-classifier';
import {GENERATED_GRADLE_MARKER} from './migration/gradle-renderer';

const descriptors = ['pom.xml', 'build.gradle', 'build.gradle.kts', 'settings.gradle', 'settings.gradle.kts'];
const exists = (file: string) => fs.stat(file).then(s => s.isFile(), () => false);

/** Stay inside the selected workspace. Never run a build to decide menu visibility. */
export async function conversionFolder(uri?: vscode.Uri): Promise<vscode.WorkspaceFolder | undefined> {
    const resource = uri ?? vscode.window.activeTextEditor?.document.uri;
    const folders = vscode.workspace.workspaceFolders ?? [];
    const owning = resource && vscode.workspace.getWorkspaceFolder(resource);
    const workspace = owning || (!uri && folders.length === 1 ? folders[0] : undefined);
    if (!workspace) return;
    const root = workspace.uri.fsPath;
    let dir = owning && resource ? resource.fsPath : root;
    if (dir !== root && await exists(dir)) dir = path.dirname(dir);
    while (dir !== root && dir.startsWith(root + path.sep)) {
        if ((await Promise.all(descriptors.map(file => exists(path.join(dir, file))))).some(Boolean)) {
            return {uri: vscode.Uri.file(dir), name: path.basename(dir), index: workspace.index};
        }
        dir = path.dirname(dir);
    }
    return workspace;
}

export function watchConversionContext(context: vscode.ExtensionContext): void {
    let revision = 0;
    async function update() {
        const id = ++revision;
        const folder = await conversionFolder();
        let maven = false, legacy = false;
        if (folder && vscode.workspace.isTrusted) {
            const root = folder.uri.fsPath;
            const kind = (await classifyProject(root)).kind;
            maven = kind === 'eligible';
            if (kind === 'gradle-present' && await exists(path.join(root, 'pom.xml'))) {
                const script = await fs.readFile(path.join(root, 'build.gradle'), 'utf8').catch(() => '');
                maven = script.startsWith(GENERATED_GRADLE_MARKER);
            }
            if (kind === 'not-maven' && !(await Promise.all(descriptors.slice(1).map(d => exists(path.join(root, d))))).some(Boolean)) {
                const doc = vscode.window.activeTextEditor?.document;
                legacy = !!doc && doc.languageId === 'java' && /\b(?:import|extends)\s+totalcross\./.test(doc.getText());
                legacy ||= await exists(path.join(root, 'totalcross-preview.json'));
            }
        }
        if (revision !== id) return;
        await Promise.all([vscode.commands.executeCommand('setContext', 'totalcross.canConvertMaven', maven),
            vscode.commands.executeCommand('setContext', 'totalcross.canConvertLegacy', legacy)]);
    }
    const refresh = () => { void update().catch(() => undefined); };
    const changes = vscode.workspace.createFileSystemWatcher('**/{pom.xml,*.gradle,*.gradle.kts,totalcross-preview.json}');
    context.subscriptions.push(changes, changes.onDidChange(refresh), changes.onDidCreate(refresh),
        changes.onDidDelete(refresh), vscode.workspace.onDidChangeWorkspaceFolders(refresh),
        vscode.workspace.onDidGrantWorkspaceTrust(refresh), vscode.window.onDidChangeActiveTextEditor(refresh),
        {dispose: () => { revision++; }});
    refresh();
}
