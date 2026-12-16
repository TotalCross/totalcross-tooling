/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

// The module 'vscode' contains the VS Code extensibility API
// Import the module and reference it with the alias vscode in your code below
import * as vscode from 'vscode';
import {createNewProject} from './creator';
import {deploy, deployAndRun} from './deployer';
import {packageProject} from './packager';
import {ConfigChecker} from './config-checker';
import {showMigrationReminderIfNeeded} from './migration/migration-reminder';
import {convertMavenProjectToGradle} from './migration/convert-project';
import {clearMigrationReminder} from './migration/reminder-state';
import {classifyProject} from './migration/project-classifier';
import {analyzeLegacyProject} from './migration/legacy-conversion-command';
import {PreviewManager, registerPreviewCommands} from './preview-commands';

// this method is called when your extension is activated
// your extension is activated the very first time the command is executed
let preview: PreviewManager | undefined;
export function activate(context: vscode.ExtensionContext) {
	new ConfigChecker().checkConfigFile();
	showMigrationReminderIfNeeded(context).catch((error) => console.error('Unable to show TotalCross migration reminder:', error));
	preview = registerPreviewCommands(context);
	/**
	 * Create new Project
	 */
	let disposable = vscode.commands.registerCommand('extension.createNewProject', function() {
		createNewProject(context);
	});
	context.subscriptions.push(disposable);

	disposable = vscode.commands.registerCommand('extension.convertToTotalCrossProject', async (uri?: vscode.Uri) => {
		await analyzeLegacyProject(context, uri ? vscode.workspace.getWorkspaceFolder(uri) : undefined);
	});
	context.subscriptions.push(disposable);
	
	/**
	 * Package
	 */
	disposable = vscode.commands.registerCommand('extension.package', packageProject);
	context.subscriptions.push(disposable);

	/**
	 * Deploy 
	 */
	disposable = vscode.commands.registerCommand('extension.deploy', deploy);
	context.subscriptions.push(disposable);

	/**
	 * Deploy and Run
	 */
	disposable = vscode.commands.registerCommand('extension.deployAndRun', deployAndRun);
	context.subscriptions.push(disposable);

	/** Convert a specifically selected legacy workspace folder, including command-palette retries. */
	disposable = vscode.commands.registerCommand('extension.convertMavenProjectToGradle', async (uri?: vscode.Uri) => {
		const folder = uri ? vscode.workspace.getWorkspaceFolder(uri) : (vscode.workspace.workspaceFolders || [])[0];
		if (!folder) {
			vscode.window.showErrorMessage('TotalCross project not found in this VS Code instance.');
			return;
		}
		await convertMavenProjectToGradle(context, folder);
	});
	context.subscriptions.push(disposable);

	/** Re-enables the Maven migration suggestion only for the selected workspace folder. */
	disposable = vscode.commands.registerCommand('extension.enableMavenConversionReminder', async (uri?: vscode.Uri) => {
		const folder = uri ? vscode.workspace.getWorkspaceFolder(uri) : (vscode.workspace.workspaceFolders || [])[0];
		if (!folder) {
			vscode.window.showErrorMessage('TotalCross project not found in this VS Code instance.');
			return;
		}
		const classification = await classifyProject(folder.uri.fsPath);
		if (classification.kind !== 'eligible') {
			vscode.window.showInformationMessage('This workspace does not have a TotalCross Maven conversion reminder to enable.');
			return;
		}
		await clearMigrationReminder(context, folder.uri.toString(), classification.projectIdentity);
		vscode.window.showInformationMessage('TotalCross Maven conversion reminder enabled for this project.');
	});
	context.subscriptions.push(disposable);

}

// this method is called when your extension is deactivated
export function deactivate() {
	return preview?.stop();
}
