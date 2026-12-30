/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import {runInNewContext} from 'vm';
import type {WebviewPanel} from 'vscode';
import {PreviewView} from '../../preview-view';

function keyboard() {
    const messages: unknown[][] = [];
    const disposable = {dispose() {}};
    const fake = {
        visible: true, onDidChangeViewState: () => disposable,
        webview: {html: '', onDidReceiveMessage: () => disposable}
    };
    const view = new PreviewView(fake as unknown as WebviewPanel, () => {});
    const script = fake.webview.html.match(/<script nonce="[^"]+">([\s\S]+?)<\/script>/);
    view.dispose();
    if (!script) throw new Error('Missing preview script');
    const frame = {getContext() { return {}; }};
    const input: any = {
        value: '', blur() {},
        addEventListener(type: string, listener: Function) { this['on' + type] = listener; }
    };
    const body = {dataset: {state: 'current'}};
    runInNewContext(script[1], {
        acquireVsCodeApi: () => ({postMessage(m: any) {
            if (m.command === 'key') messages.push(Array.from(m.values));
        }}),
        window: {addEventListener() {}},
        document: {body, addEventListener() {}, getElementById: (id: string) => id === 'frame' ? frame : id === 'keyboard' ? input : {hidden: true}}
    }, {timeout: 1000});
    function send(type: string, key: string, code: string, extra: object = {}) {
        let prevented = false;
        input['on' + type]({type, key, code, keyCode: key.toUpperCase().charCodeAt(0),
            preventDefault() { prevented = true; }, ...extra});
        return prevented;
    }
    return {messages, input, body, send};
}

suite('Preview keyboard', () => {
    test('uses text and releases the original key even after Shift changes', () => {
        const {send, messages} = keyboard();
        send('keydown', 'Shift', 'ShiftLeft', {shiftKey: true});
        send('keydown', 'P', 'KeyP', {shiftKey: true});
        send('keyup', 'Shift', 'ShiftLeft');
        send('keyup', 'p', 'KeyP');
        send('keydown', 'o', 'KeyO');
        send('keyup', 'o', 'KeyO');
        assert.deepStrictEqual(messages, [[80,true,4],[80,false,4],[111,true,0],[111,false,0]]);
    });
    test('sends Backspace repeats and releases once on blur', () => {
        const {send, messages, input} = keyboard();
        send('keydown', 'Backspace', 'Backspace', {keyCode: 8});
        send('keydown', 'Backspace', 'Backspace', {keyCode: 8, repeat: true});
        input.onblur();
        send('keyup', 'Backspace', 'Backspace', {keyCode: 8});
        assert.deepStrictEqual(messages, [[-1011,true,0],[-1011,true,0],[-1011,false,0]]);
    });
    test('keeps navigation distinct from punctuation and passes editor shortcuts through', () => {
        const {send, messages} = keyboard();
        for (const mods of [{ctrlKey:true}, {metaKey:true}]) {
            assert.strictEqual(send('keydown', 's', 'KeyS', mods), false);
        }
        assert.strictEqual(send('keydown', 'Tab', 'Tab'), false);
        send('keydown', 'ArrowLeft', 'ArrowLeft', {shiftKey:true});
        send('keyup', 'ArrowLeft', 'ArrowLeft');
        send('keydown', '%', 'Digit5', {shiftKey:true});
        send('keyup', '5', 'Digit5');
        assert.deepStrictEqual(messages, [[-1006,true,4],[-1006,false,4],[37,true,4],[37,false,4]]);
    });
    test('accepts AltGraph and commits composed text once', () => {
        const {send, messages, input} = keyboard();
        send('keydown', '@', 'KeyQ', {altKey:true, ctrlKey:true, getModifierState:(s:string)=>s==='AltGraph'});
        send('keyup', 'q', 'KeyQ');
        input.oncompositionstart();
        send('keydown', 'Dead', 'Quote', {isComposing:true});
        send('keydown', 'a', 'KeyA', {isComposing:true});
        input.oncompositionend({data:'a\u0303'});
        input.oncompositionend({data:'ã'});
        assert.deepStrictEqual(messages, [[64,true,0],[64,false,0],[227,true,0],[227,false,0]]);
    });
    test('drops abandoned compositions and keys on an error frame', () => {
        const {send, messages, input, body} = keyboard();
        input.oncompositionstart();
        input.onblur();
        input.oncompositionend({data:'x'});
        body.dataset.state = 'error';
        send('keydown', 'a', 'KeyA');
        assert.deepStrictEqual(messages, []);
    });
    test('sends only committed IME text, clears the buffer and ignores non-BMP characters', () => {
        const {input, messages} = keyboard();
        input.oncompositionstart();
        input.value = 'a';
        input.oninput({inputType:'insertCompositionText', isComposing:true});
        input.value = 'a\u0303';
        input.oncompositionend({data:input.value});
        assert.strictEqual(input.value, '');
        input.oninput({inputType:'insertCompositionText'});
        input.value = 'ç😀';
        input.oninput({inputType:'insertText'});
        assert.strictEqual(input.value, '');
        assert.deepStrictEqual(messages, [[227,true,0],[227,false,0],[231,true,0],[231,false,0]]);
    });
    test('keeps Tab, dead keys and shortcuts out of the worker', () => {
        const {input, send, messages} = keyboard();
        for (const key of ['Tab', 'Dead', 'Shift', 'AltGraph', 'Process']) {
            assert.strictEqual(send('keydown', key, 'Unknown'), false);
        }
        send('keydown', 'e', 'KeyE', {keyCode:229});
        input.value = 'ignored';
        input.oninput({inputType:'insertFromPaste'});
        assert.strictEqual(input.value, '');
        assert.deepStrictEqual(messages, []);
    });
    test('preserves Option text and releases the first code before a modified repeat', () => {
        const {send, messages} = keyboard();
        send('keydown', 'ø', 'KeyO', {altKey:true});
        send('keydown', 'o', 'KeyO', {repeat:true});
        send('keyup', 'o', 'KeyO');
        assert.deepStrictEqual(messages, [[248,true,0],[248,false,0],[111,true,0],[111,false,0]]);
    });
});
