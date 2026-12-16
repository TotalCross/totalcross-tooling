/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import {PassThrough} from 'stream';
import {Socket} from 'net';
import {Kind, packet, pixels, receive} from '../../preview-wire';

suite('Preview wire', () => {
    test('decodes fragmented and adjacent control messages', async () => {
        const stream = new PassThrough();
        const received: string[] = [];
        const done = new Promise<void>((resolve, reject) => {
            stream.on('error', reject);
            receive(stream as unknown as Socket, 'session', (kind, id, data) => {
                received.push([kind, id, data.toString()].join('/'));
                if (received.length === 2) resolve();
            });
        });
        const first = packet(Kind.Ready, 0, 'session', 'hello');
        stream.write(first.subarray(0, 8));
        await new Promise(resolve => setImmediate(resolve));
        stream.end(Buffer.concat([first.subarray(8), packet(Kind.ShowReady, 17, 'session')]));
        await done;
        assert.deepStrictEqual(received, ['2/0/hello', '14/17/']);
    });

    test('preserves alpha and ignores row padding', () => {
        const payload = Buffer.alloc(40);
        [1, 2, 2].forEach((n, i) => payload.writeUInt32BE(n, i * 4));
        payload.writeDoubleBE(2, 12);
        payload.writeUInt32BE(4, 20);
        payload.writeUInt32BE(0xff336699, 24);
        payload.writeUInt32BE(0x80abcdef, 32);
        assert.deepStrictEqual([...new Uint8Array(pixels(payload).rgba)], [51, 102, 153, 255, 171, 205, 239, 128]);
        assert.throws(() => pixels(payload.subarray(1)));
        payload.writeUInt32BE(0xffffffff, 8);
        assert.throws(() => pixels(payload));
    });
});
