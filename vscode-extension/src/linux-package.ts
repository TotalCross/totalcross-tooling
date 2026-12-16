/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as path from 'path';
import {promises as fs} from 'fs';

export interface LinuxPackage {
    dir: string;
    name: string;
    arch: string;
    files: string[];
    built: number;
}

async function architecture(file: string) {
    const h = await fs.open(file, 'r');
    try {
        const header = Buffer.alloc(20);
        if ((await h.read(header, 0, 20, 0)).bytesRead !== 20 || header.readUInt32BE() !== 0x7f454c46 || header[5] !== 1) return;
        const machine = header.readUInt16LE(18);
        if (machine === 40 && header[4] === 1) return 'ARM';
        if (machine === 183 && header[4] === 2) return 'ARM64';
    } finally { await h.close(); }
}

/** Never recursively upload a build tree, credentials or symbolic links. */
export async function linuxPackage(dir: string): Promise<LinuxPackage | undefined> {
    try {
        if (!(await fs.lstat(dir)).isDirectory()) return;
        const files = (await fs.readdir(dir, {withFileTypes: true})).filter(f => f.isFile() && !f.name.startsWith('.')).map(f => f.name);
        const apps = files.filter(f => files.includes(f + '.tcz'));
        if (apps.length !== 1 || !files.includes('libtcvm.so')) return;
        const name = apps[0];
        const arch = await architecture(path.join(dir, name));
        if (!arch || await architecture(path.join(dir, 'libtcvm.so')) !== arch) return;
        const payload = files.filter(f => f === name || /\.(?:so|tcz)$/i.test(f));
        const tcz = await fs.stat(path.join(dir, name + '.tcz'));
        if (tcz.size === 0) return;
        return {dir, name, arch, files: payload, built: tcz.mtimeMs};
    } catch { return; }
}

/** Bound the freshness check and ask for confirmation if freshness is unknown. */
export async function possiblyOutdated(pkg: LinuxPackage, root: string, descriptors: string[]) {
    const files = descriptors.map(name => path.join(root, name));
    const queue = [path.join(root, 'src')];
    let remaining = 1500;
    try {
        while (queue.length) {
            const dir = queue.pop()!;
            for (const entry of await fs.readdir(dir, {withFileTypes: true})) {
                if (--remaining < 0 || entry.isSymbolicLink()) return true;
                const file = path.join(dir, entry.name);
                if (entry.isDirectory()) queue.push(file);
                else files.push(file);
            }
        }
        for (const file of files) if ((await fs.stat(file)).mtimeMs > pkg.built) return true;
        return false;
    } catch { return true; }
}

interface Transport {
    putFiles(files: {local: string; remote: string}[]): Promise<unknown>;
    execCommand(command: string): Promise<{code: number | null}>;
}

export async function transfer(ssh: Transport, pkg: LinuxPackage, remote: string, launch: boolean) {
    const quote = (s: string) => "'" + s.replace(/'/g, "'\"'\"'") + "'";
    await ssh.putFiles(pkg.files.map(file => ({local: path.join(pkg.dir, file), remote: path.posix.join(remote, file)})));
    if (!launch) return true;
    const app = quote('./' + pkg.name);
    const result = await ssh.execCommand('cd ' + quote(remote) + ' && chmod +x ' + app + ' && DISPLAY=:0 ' + app);
    return result.code === 0;
}
