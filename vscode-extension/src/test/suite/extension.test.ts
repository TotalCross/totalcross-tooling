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

suite('Command palette', () => {
    test('retains aliases and shows only contextual actions', () => {
        const manifest = vscode.extensions.getExtension('TotalCross.vscode-totalcross')!.packageJSON;
        const palette = manifest.contributes.menus.commandPalette as {command: string; when: string}[];
        const rules = new Map(palette.map(entry => [entry.command, entry.when]));
        assert.strictEqual(rules.size, manifest.contributes.commands.length);
        for (const alias of ['extension.run', 'extension.previewReload', 'totalcross.previewRefresh',
            'extension.deployAndRun', 'extension.enableMavenConversionReminder']) {
            assert.strictEqual(rules.get(alias), 'false');
        }
        assert.strictEqual(rules.get('extension.previewStop'), 'totalcross.previewActive');
        assert.ok(rules.get('extension.convertMavenProjectToGradle')?.includes('totalcross.canConvertMaven'));
        const properties = manifest.contributes.configuration.properties;
        assert.strictEqual(properties['totalcross.suggestGradleConversion'].default, false);
        assert.strictEqual(properties['totalcross.livePreview.framePollInterval'], undefined);
    });
});
