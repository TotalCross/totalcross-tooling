/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';
import {configurationClassPath, configPath, PreviewConfiguration, readPreviewConfiguration} from './preview-config';

export type ConfigurationSnapshot = {key: string; config: PreviewConfiguration} | {key: string; error: string};

export function launcherArguments(configured: string[], size: string): string[] {
    const args = [...configured];
    const screen = args.findIndex(arg => arg.toLowerCase() === '/scr');
    if (screen < 0) args.push('/scr', size);
    else args[screen + 1] = size;
    return args;
}

export async function readSnapshot(root: string): Promise<ConfigurationSnapshot> {
    try {
        const config = await readPreviewConfiguration(configPath(root));
        // Preserve search order, ignore formatting, unused fields and duplicate resolved paths.
        const key = JSON.stringify([config.mainWindow, launcherArguments(config.launcherArgs, ''), configurationClassPath(config, root)]);
        return {key, config};
    } catch (e) {
        const error = 'Check totalcross-preview.json. ' + (e instanceof Error ? e.message : String(e));
        return {key: error, error};
    }
}

/** A rename may report delete/create/change and a document save in any order. */
export function watchConfiguration(folder: vscode.WorkspaceFolder,
                                   changed: (snapshot: ConfigurationSnapshot) => void): vscode.Disposable {
    const file = configPath(folder.uri.fsPath);
    const watcher = vscode.workspace.createFileSystemWatcher(new vscode.RelativePattern(folder, 'totalcross-preview.json'));
    let timer: NodeJS.Timeout | undefined;
    let ticket = 0;
    function schedule(uri: vscode.Uri) {
        if (uri.fsPath !== file) return;
        const id = ++ticket;
        clearTimeout(timer);
        timer = setTimeout(async () => {
            const snapshot = await readSnapshot(folder.uri.fsPath);
            if (ticket === id) changed(snapshot);
        }, 80);
    }
    const save = vscode.workspace.onDidSaveTextDocument(doc => schedule(doc.uri));
    watcher.onDidCreate(schedule);
    watcher.onDidChange(schedule);
    watcher.onDidDelete(schedule);
    return new vscode.Disposable(() => {
        ticket++;
        clearTimeout(timer);
        watcher.dispose();
        save.dispose();
    });
}
