/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import * as vscode from 'vscode';
import {previewAction} from '../../preview-commands';

suite('Preview actions', () => {
    test('opens Problems twice without toggling it closed', async () => {
        const id = previewAction('showProblems');
        assert.strictEqual(id, 'workbench.action.problems.focus');
        assert.ok((await vscode.commands.getCommands()).includes(id));
        await vscode.commands.executeCommand(id);
        await vscode.commands.executeCommand(id);
    });

    test('limits webview messages to known actions', () => {
        assert.strictEqual(previewAction('extension.previewDiagnostics'), 'extension.previewDiagnostics');
        for (const id of ['workbench.action.problems', 'workbench.action.closeWindow', '__proto__', null]) {
            assert.strictEqual(previewAction(id), undefined);
        }
    });
});
