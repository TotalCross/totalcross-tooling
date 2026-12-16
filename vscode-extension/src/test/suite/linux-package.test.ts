/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import * as os from 'os';
import * as path from 'path';
import {promises as fs} from 'fs';
import {linuxPackage, possiblyOutdated, transfer} from '../../linux-package';

suite('Device deployment', () => {
    test('requires matching ARM binaries, filters payload and keeps launch explicit', async () => {
        const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-arm-'));
        try {
            const file = (name: string) => path.join(dir, name);
            const header = Buffer.alloc(20);
            header.writeUInt32BE(0x7f454c46);
            header[4] = header[5] = 1;
            header[18] = 40;
            await fs.writeFile(file('App.tcz'), 'tcz');
            assert.equal(await linuxPackage(dir), undefined);
            await fs.writeFile(file('App'), header);
            header[18] = 62;
            await fs.writeFile(file('libtcvm.so'), header);
            assert.equal(await linuxPackage(dir), undefined);
            header[18] = 40;
            await fs.writeFile(file('libtcvm.so'), header);
            await fs.writeFile(file('.env'), 'ignored');
            await fs.mkdir(file('src'));
            const pkg = (await linuxPackage(dir))!;
            assert.equal(pkg.arch, 'ARM');
            assert.equal(await possiblyOutdated(pkg, dir, []), false);
            assert.equal(await possiblyOutdated({...pkg, built: 0}, dir, ['App']), true);
            let commands = 0;
            const ssh = {
                async putFiles(files: {local: string; remote: string}[]) {
                    assert.deepEqual(files.map(f => path.basename(f.local)).sort(), ['App', 'App.tcz', 'libtcvm.so']);
                },
                async execCommand(command: string) {
                    commands++;
                    assert.ok(command.includes("'/tmp/a'\"'\"'b'"));
                    return {code: 1};
                }
            };
            assert.ok(await transfer(ssh, pkg, '/tmp/app', false));
            assert.equal(commands, 0);
            assert.equal(await transfer(ssh, pkg, "/tmp/a'b", true), false);
            assert.equal(commands, 1);
        } finally { await fs.rm(dir, {recursive: true, force: true}); }
    });
});
