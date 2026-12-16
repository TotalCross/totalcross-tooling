/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import {spawn, ChildProcess} from 'child_process';
import {randomBytes} from 'crypto';
import {createServer, Socket} from 'net';
import * as path from 'path';
import {Kind, LARGE_FRAMES, packet, pixels, Pixels, receive} from './preview-wire';
import type {IdeModel} from './ide-model';

interface Request {
    id: number;
    ack: Kind;
    confirmed: boolean;
    candidate?: Pixels;
    resolve: () => void;
    reject: (error: Error) => void;
    timer: NodeJS.Timeout;
}

/** One process, one authenticated loopback connection and one pending visual request. */
export class PreviewWorker {
    private readonly server = createServer();
    private readonly token = randomBytes(24).toString('hex');
    private socket?: Socket;
    private child?: ChildProcess;
    private exited?: Promise<void>;
    private stopping?: Promise<void>;
    private pending?: Request;
    private generation = -1;
    private onConnect?: (error?: Error) => void;
    private failed = false;

    constructor(private readonly present: (frame: Pixels, id: number) => void,
                private readonly diagnostic: (message: string) => void) {}

    get alive(): boolean { return !this.failed && !this.stopping && !!this.socket && !this.socket.destroyed; }

    async start(jar: string, model: IdeModel, flags: string[], main: string, args: string[], id: number, profile: number[]): Promise<void> {
        const address = '127.0.0.1';
        await new Promise<void>((resolve, reject) => {
            const timer = setTimeout(() => this.fail(Error('Companion did not connect within 15 seconds')), 15000);
            this.onConnect = error => {
                clearTimeout(timer);
                this.onConnect = undefined;
                if (error) reject(error); else resolve();
            };
            this.server.once('error', error => this.fail(error));
            this.server.once('connection', socket => {
                this.server.close();
                this.socket = socket;
                socket.setNoDelay();
                socket.on('error', error => this.fail(error));
                socket.once('close', () => this.fail(Error('Preview worker disconnected')));
                receive(socket, this.token, (type, request, body) => this.message(type, request, body));
                this.send(Kind.Hello, 0, LARGE_FRAMES);
            });
            this.server.listen(0, address, () => {
                const bound = this.server.address();
                if (this.stopping || !bound || typeof bound === 'string') return;
                const cp = [...new Set([...model.outputs, ...model.classpath, ...model.modulepath])];
                const command = [...flags, '-Djava.awt.headless=true', '-Dapple.awt.UIElement=true', '-cp', jar,
                    'com.totalcross.tooling.worker.PreviewWorkerMain', String(bound.port), this.token, cp.join(path.delimiter)];
                const child = this.child = spawn(model.java, command, {
                    cwd: model.root, stdio: ['ignore', 'pipe', 'pipe'], windowsHide: true, shell: false
                });
                this.exited = new Promise(done => child.once('close', (code, signal) => {
                    done();
                    this.fail(Error('Preview worker stopped (' + (signal || code) + ')'));
                }));
                child.once('error', error => this.fail(error));
                for (const stream of [child.stdout, child.stderr]) {
                    stream?.on('data', (data: Buffer) => this.diagnostic(data.toString().trimEnd()));
                }
            });
        });
        const started = this.request(Kind.Start, Kind.Ready, id, [main, ...args].join('\n'));
        this.control(Kind.Resize, profile);
        await started;
    }

    show(name: string, id: number): Promise<void> { return this.request(Kind.Show, Kind.ShowReady, id, name); }

    control(kind: Kind.Pointer | Kind.Key | Kind.Resize, values: Array<number | boolean>): void {
        if (this.alive) this.send(kind, 0, values.join(','));
    }

    private send(kind: Kind, id: number, text = ''): void {
        if (!this.socket || this.socket.destroyed) throw Error('Preview worker unavailable');
        this.socket.write(packet(kind, id, this.token, text));
    }

    private request(kind: Kind, ack: Kind, id: number, payload: string): Promise<void> {
        if (this.pending || !this.alive) return Promise.reject(Error('Preview worker unavailable or busy'));
        this.generation = -1;
        return new Promise((resolve, reject) => {
            const timer = setTimeout(() => this.fail(Error('Timed out waiting for a rendered component')), 16000);
            this.pending = {id, ack, resolve, reject, timer, confirmed: false};
            try { this.send(kind, id, payload); } catch (error) { this.fail(error as Error); }
        });
    }

    private message(type: Kind, id: number, data: Buffer): void {
        if (this.stopping) return;
        if (type === Kind.Ready && id === 0 && this.onConnect) { this.onConnect?.(); return; }
        if (type === Kind.Diagnostic) { this.diagnostic(data.toString()); return; }
        const p = this.pending;
        if (type === Kind.Error) {
            if (p && id === p.id) {
                clearTimeout(p.timer);
                this.pending = undefined;
                p.reject(Error(data.toString()));
            } else this.diagnostic(data.toString());
            return;
        }
        if (type === Kind.Frame && id === this.generation) { this.present(pixels(data), id); return; }
        if (!p || p.id !== id) return;
        if (type === p.ack) p.confirmed = true;
        if (type === Kind.Frame) p.candidate = pixels(data);
        if (p.confirmed && p.candidate) {
            clearTimeout(p.timer);
            this.pending = undefined;
            this.generation = id;
            this.present(p.candidate, id);
            p.resolve();
        }
    }

    private fail(error: Error): void {
        if (this.failed) return;
        this.failed = true;
        this.onConnect?.(error);
        if (this.pending) {
            clearTimeout(this.pending.timer);
            this.pending.reject(error);
            this.pending = undefined;
        }
        if (!this.stopping) this.diagnostic(error.message);
    }

    stop(): Promise<void> {
        return this.stopping ??= Promise.resolve().then(async () => {
            this.fail(Error('Preview stopped'));
            if (this.server.listening) this.server.close();
            if (this.socket && !this.socket.destroyed) this.socket.end(packet(Kind.Stop, 0, this.token));
            if (this.child && this.exited) {
                const child = this.child;
                const terminate = setTimeout(() => child.kill(), 900);
                const force = setTimeout(() => child.kill('SIGKILL'), 2300);
                try { await this.exited; } finally { clearTimeout(terminate); clearTimeout(force); }
            }
            this.socket?.destroy();
        });
    }
}
