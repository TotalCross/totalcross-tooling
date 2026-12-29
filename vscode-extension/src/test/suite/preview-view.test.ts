/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import * as vscode from 'vscode';
import {PreviewView} from '../../preview-view';

suite('Preview panel', () => {
    test('keeps only the newest hidden frame and releases input without a second request', () => {
        const receive = new vscode.EventEmitter<unknown>();
        const visibility = new vscode.EventEmitter<void>();
        const sent: any[] = [];
        const fake = {
            visible: true, onDidChangeViewState: visibility.event,
            webview: {onDidReceiveMessage: receive.event, postMessage: async (m: any) => { sent.push(m); return true; }}
        };
        const view = new PreviewView(fake as unknown as vscode.WebviewPanel, () => {});
        try {
            receive.fire({type: 'ready'});
            view.begin(1, 'file:///demo', 'App');
            fake.visible = false;
            visibility.fire();
            assert.equal(sent.pop().type, 'release-input');
            for (let i = 0; i < 100; i++) {
                view.offer({width: 1, height: 1, density: 1.5, rgba: new Uint8Array([i, 0, 0, 255]).buffer}, 1);
            }
            assert.equal(sent.filter(m => m.type === 'frame').length, 0);
            fake.visible = true;
            visibility.fire();
            const frames = sent.filter(m => m.type === 'frame');
            assert.equal(frames.length, 1);
            assert.equal(new Uint8Array(frames[0].rgba)[0], 99);
            assert.equal(frames[0].density, 1.5);
        } finally {
            view.dispose();
            receive.dispose();
            visibility.dispose();
        }
    });
});
