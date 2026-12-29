/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as vscode from 'vscode';

/** VS Code targets the active group. Never focus a group to lock it. */
export function reservePreviewGroup(panel: vscode.WebviewPanel, previous: readonly vscode.ViewColumn[],
                                    log: vscode.OutputChannel): vscode.Disposable {
    const groups = vscode.window.tabGroups;
    let finished = false;
    const check = () => {
        if (finished || !panel.visible || !panel.viewColumn) return;
        const group = groups.all.find(g => g.viewColumn === panel.viewColumn);
        if (!group) return;
        const tab = group.tabs.find(t => t.input instanceof vscode.TabInputWebview &&
            (t.input.viewType === panel.viewType || t.input.viewType === 'mainThreadWebview-' + panel.viewType));
        if (!tab) return;
        if (previous.includes(group.viewColumn) || group.tabs.length !== 1 || groups.all.length <= previous.length || groups.all.length < 2) {
            finished = true;
            return;
        }
        if (!panel.active || !group.isActive || group.activeTab !== tab) return;
        // Give up after the first activation. A subsequent native unlock is intentional.
        finished = true;
        void vscode.commands.executeCommand('workbench.action.lockEditorGroup').then(undefined, () =>
            log.appendLine('Use View: Lock Editor Group to keep the preview beside the source.'));
    };
    const subscriptions = [panel.onDidChangeViewState(check), groups.onDidChangeTabGroups(check), groups.onDidChangeTabs(check)];
    check();
    return new vscode.Disposable(() => {
        finished = true;
        subscriptions.forEach(s => s.dispose());
    });
}
