/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import {Socket} from 'net';

// Values are append-only ordinals of tooling-protocol MessageType.
export enum Kind { Hello, Start, Ready, Frame, Resize, Pointer, Key, Reload, ReloadReady,
    Diagnostic, Stop, Closed, Error, Show, ShowReady }
const MAGIC = 0x54435650;
const HEADER = 23;
const LIMIT = 4 * 1024 * 1024;
export const LARGE_FRAMES = 'frames-v1-32m';
export const FRAME_LIMIT = 32 * 1024 * 1024;
export interface Pixels {width: number; height: number; density: number; rgba: ArrayBuffer;}

export function packet(kind: Kind, id: number, token: string, text = ''): Buffer {
    const size = Buffer.byteLength(text), auth = Buffer.byteLength(token);
    if (size > LIMIT || auth > 256 || !Number.isSafeInteger(id) || id < 0) throw Error('Invalid preview command');
    const buf = Buffer.allocUnsafe(HEADER + auth + size);
    buf.writeUInt32BE(MAGIC);
    buf.writeUInt16BE(1, 4);
    buf[6] = kind;
    buf.writeBigUInt64BE(BigInt(id), 7);
    buf.writeUInt32BE(auth, 15);
    buf.writeUInt32BE(size, 19);
    buf.write(token, HEADER);
    buf.write(text, HEADER + auth);
    return buf;
}

/** Read exactly one validated body at a time, including fragmented socket deliveries. */
export function receive(socket: Socket, token: string, accept: (type: Kind, id: number, data: Buffer) => void): void {
    const auth = Buffer.from(token);
    let header: Buffer | null = null;
    socket.on('readable', () => {
        try {
            while (!socket.destroyed) {
                header ??= socket.read(HEADER);
                if (!header) return;
                const kind: Kind = header[6];
                const id = Number(header.readBigUInt64BE(7));
                const length = header.readUInt32BE(19);
                if (header.readUInt32BE() !== MAGIC || header.readUInt16BE(4) !== 1 || kind > Kind.ShowReady ||
                    !Number.isSafeInteger(id) || header.readUInt32BE(15) !== auth.length ||
                    length > (kind === Kind.Frame ? FRAME_LIMIT : LIMIT)) throw Error('Invalid preview header');
                const body: Buffer | null = socket.read(auth.length + length);
                if (!body) return;
                if (!body.subarray(0, auth.length).equals(auth)) throw Error('Unexpected preview session');
                header = null;
                accept(kind, id, body.subarray(auth.length));
            }
        } catch (error) { socket.destroy(error as Error); }
    });
}

export function pixels(data: Buffer): Pixels {
    if (data.length < 24 || data.length > FRAME_LIMIT) throw Error('Invalid preview payload size');
    const width = data.readUInt32BE(), height = data.readUInt32BE(4), stride = data.readUInt32BE(8);
    const density = data.readDoubleBE(12), count = data.readUInt32BE(20);
    if (!width || !height || stride < width || stride * height !== count || data.length !== 24 + count * 4 ||
        !Number.isFinite(density) || density <= 0) throw Error('Invalid preview dimensions');
    // Network bytes A R G B become R G B A. Own the exact range posted to the webview.
    const rgba = new ArrayBuffer(width * height * 4);
    const dst = new Uint8Array(rgba);
    for (let y = 0, j = 0; y < height; y++) {
        let i = 24 + y * stride * 4;
        for (let x = 0; x < width; x++, i += 4) {
            dst[j++] = data[i + 1]; dst[j++] = data[i + 2]; dst[j++] = data[i + 3]; dst[j++] = data[i];
        }
    }
    return {width, height, density, rgba};
}
