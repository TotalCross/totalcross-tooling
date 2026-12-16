/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import * as vscode from 'vscode';
import {resolveProject, ProjectDiscovery} from './project-discovery';

export async function commandProject(action: string, uri?: vscode.Uri, sessionRoot?: string) {
    let cancelled = false;
    const project = await resolveProject({
        projectUri: uri?.fsPath, activeEditorUri: vscode.window.activeTextEditor?.document.uri.fsPath,
        sessionRoot, workspaceFolders: vscode.workspace.workspaceFolders?.map(folder => folder.uri.fsPath),
        pickProject: async items => {
            const choice = await vscode.window.showQuickPick(items.map(item => ({
                label: item.moduleRoot, description: item.buildTool, item
            })), {placeHolder: 'Select the application to ' + action});
            cancelled = !choice;
            return choice?.item;
        }
    });
    return {project, cancelled};
}

export async function packageProject(uri?: vscode.Uri, sessionRoot?: string): Promise<void> {
    if (!vscode.workspace.isTrusted) return;
    const {project, cancelled} = await commandProject('package', uri, sessionRoot);
    if (cancelled) return;
    if (!project) {
        void vscode.window.showErrorMessage('Open a Maven or Gradle project and select its application module.');
        return;
    }
    await packageModule(project);
}

export async function packageModule(project: ProjectDiscovery) {
    const tool = project.buildTool === 'gradle' ? 'Gradle' : project.buildTool === 'maven' ? 'Maven' : 'Mixed';
    if (!project.packagingAvailable || !project.executable) {
        const sdk = project.sdkPresent ? ' The TotalCross SDK alone supports Preview.' : '';
        const open = await vscode.window.showWarningMessage(tool + ' project detected. ' + project.warning + sdk, 'Open Build File');
        if (open) await vscode.window.showTextDocument(vscode.Uri.joinPath(vscode.Uri.file(project.moduleRoot), project.descriptors[0]));
        return;
    }
    if (project.warning && !await vscode.window.showWarningMessage(
        project.warning + ' Use ' + project.executable + ' instead?', 'Use Local Tool')) return;
    const args = project.buildTool === 'gradle' ? ['totalcrossPackage', '--console=plain'] : ['package'];
    const run = new vscode.ShellExecution(project.executable, args, {cwd: project.moduleRoot});
    const task = new vscode.Task({type: 'totalcross', module: project.moduleRoot}, vscode.TaskScope.Workspace,
        'Package (' + tool + ')', 'TotalCross', run);
    await vscode.tasks.executeTask(task);
}
