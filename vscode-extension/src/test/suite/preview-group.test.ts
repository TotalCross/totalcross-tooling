/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import * as vscode from 'vscode';
import {reservePreviewGroup} from '../../preview-group';

suite('Preview group', () => {
    test('leaves shared editor groups alone', async () => {
        const previous = vscode.window.tabGroups.all.map(g => g.viewColumn);
        const group = vscode.window.tabGroups.activeTabGroup;
        const panel = vscode.window.createWebviewPanel('testPreview', 'Test Preview', group.viewColumn);
        const log = vscode.window.createOutputChannel('Test Preview');
        const guard = reservePreviewGroup(panel, previous, log);
        try {
            assert.strictEqual(panel.viewColumn, group.viewColumn);
            assert.ok(previous.includes(group.viewColumn));
        } finally {
            guard.dispose();
            log.dispose();
            panel.dispose();
        }
    });
});
