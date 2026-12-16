/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

// The module 'vscode' contains the VS Code extensibility API
// Import the module and reference it with the alias vscode in your code below
import * as vscode from 'vscode';
import {conversionFolder, watchConversionContext} from './command-context';
import {createNewProject} from './creator';
import {deploy, deployAndRun} from './deployer';
import {packageProject} from './packager';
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
	watchConversionContext(context);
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
		const folder = await conversionFolder(uri) ?? (uri ? undefined : await vscode.window.showWorkspaceFolderPick());
		if (folder && vscode.workspace.isTrusted) await analyzeLegacyProject(context, folder);
	});
	context.subscriptions.push(disposable);
	
	/**
	 * Package
	 */
	disposable = vscode.commands.registerCommand('extension.package', (uri?: vscode.Uri) => packageProject(uri, preview?.sessionRoot));
	context.subscriptions.push(disposable);

	/**
	 * Deploy 
	 */
	disposable = vscode.commands.registerCommand('extension.deploy', (uri?: vscode.Uri) => deploy(uri, preview?.sessionRoot));
	context.subscriptions.push(disposable);

	/**
	 * Deploy and Run
	 */
	disposable = vscode.commands.registerCommand('extension.deployAndRun', (uri?: vscode.Uri) => deployAndRun(uri, preview?.sessionRoot));
	context.subscriptions.push(disposable);

	/** Convert a specifically selected legacy workspace folder, including command-palette retries. */
	disposable = vscode.commands.registerCommand('extension.convertMavenProjectToGradle', async (uri?: vscode.Uri) => {
		const folder = await conversionFolder(uri) ?? (uri ? undefined : await vscode.window.showWorkspaceFolderPick());
		if (!folder) {
			vscode.window.showErrorMessage('TotalCross project not found in this VS Code instance.');
			return;
		}
		if (!vscode.workspace.isTrusted) return;
		const action = await vscode.window.showWarningMessage(
			'Convert Maven project in ' + folder.uri.fsPath + ' to Gradle?',
			{modal: true, detail: 'This writes Gradle files and runs the wrapper. The POM is backed up after successful validation.'},
			'Convert');
		if (action === 'Convert') await convertMavenProjectToGradle(context, folder);
	});
	context.subscriptions.push(disposable);

	/** Re-enables the Maven migration suggestion only for the selected workspace folder. */
	disposable = vscode.commands.registerCommand('extension.enableMavenConversionReminder', async (uri?: vscode.Uri) => {
		const folder = await conversionFolder(uri) ?? (uri ? undefined : await vscode.window.showWorkspaceFolderPick());
		if (!folder) {
			vscode.window.showErrorMessage('TotalCross project not found in this VS Code instance.');
			return;
		}
		const classification = await classifyProject(folder.uri.fsPath);
		if (classification.kind !== 'eligible') {
			vscode.window.showInformationMessage('This workspace does not have a TotalCross Maven conversion reminder to enable.');
			return;
		}
		await vscode.workspace.getConfiguration('totalcross', folder.uri).update(
			'suggestGradleConversion', true, vscode.ConfigurationTarget.WorkspaceFolder);
		await clearMigrationReminder(context, folder.uri.toString(), classification.projectIdentity);
		vscode.window.showInformationMessage('TotalCross Maven conversion reminder enabled for this project.');
	});
	context.subscriptions.push(disposable);

}

// this method is called when your extension is deactivated
export function deactivate() {
	return preview?.stop();
}
