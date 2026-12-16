/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import * as assert from 'assert';
import * as vscode from 'vscode';

suite('Extension Test Suite', () => {

	test('registers canonical Preview commands on activation', async () => {
		const extension = vscode.extensions.getExtension('TotalCross.vscode-totalcross');
		assert.ok(extension, 'Expected the installed or development extension');
		await extension.activate();
		const commands = await vscode.commands.getCommands(true);
		for (const command of [
			'extension.preview',
			'extension.previewReload',
			'extension.previewStop',
			'extension.previewSelectMainWindow',
			'extension.previewOpenConfig',
			'totalcross.previewBuild',
			'totalcross.previewRefresh'
		]) {
			assert.ok(commands.includes(command), `Expected registered command ${command}`);
		}
	});
});
