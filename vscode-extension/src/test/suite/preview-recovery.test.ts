/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import * as vscode from 'vscode';
import {PreviewView} from '../../preview-view';

suite('Preview recovery', () => {
    test('discards pending pixels and input on failure, including a delayed acknowledgement', () => {
        const receive = new vscode.EventEmitter<unknown>();
        const visibility = new vscode.EventEmitter<void>();
        const sent: any[] = [], actions: any[] = [];
        const panel = {
            visible: true, onDidChangeViewState: visibility.event,
            webview: {onDidReceiveMessage: receive.event, postMessage: async (m: any) => { sent.push(m); return true; }}
        };
        const view = new PreviewView(panel as unknown as vscode.WebviewPanel, m => actions.push(m));
        const pixels = {width: 1, height: 1, density: 1, rgba: new ArrayBuffer(4)};
        const frames = () => sent.filter(m => m.type === 'frame').map(m => m.revision);
        try {
            receive.fire({type: 'ready'});
            view.begin(1, 'root', 'Poster');
            view.offer(pixels, 1);
            view.begin(2, 'root', 'Poster');
            view.offer(pixels, 2);
            view.note('Postcard unavailable at Poster.java:24', 'reload');
            view.note('late status');
            receive.fire({type: 'ack', serial: 1});
            view.offer(pixels, 2);
            receive.fire({command: 'key', revision: 2});
            assert.deepStrictEqual(frames(), [1]);
            assert.strictEqual(sent[sent.length - 1].problem, 'reload');
            view.begin(3, 'root', 'Badge');
            receive.fire({type: 'ready'});
            assert.strictEqual(sent[sent.length - 1].problem, undefined);
            view.offer(pixels, 2);
            view.offer(pixels, 3);
            receive.fire({command: 'pointer', revision: 2});
            receive.fire({command: 'pointer', revision: 3});
            assert.deepStrictEqual(actions, [{command: 'pointer', revision: 3}]);
            assert.deepStrictEqual(frames(), [1, 3]);
        } finally {
            view.dispose();
            receive.dispose();
            visibility.dispose();
        }
    });
});
