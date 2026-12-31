/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import {promises as fs} from 'fs';
import * as os from 'os';
import * as path from 'path';
import {configPath} from '../../preview-config';
import {readSnapshot} from '../../preview-config-watch';

suite('Live Preview disk configuration', () => {
    let root: string, file: string;
    setup(async () => {
        root = await fs.mkdtemp(path.join(os.tmpdir(), 'preview-'));
        file = configPath(root);
    });
    teardown(async () => fs.rm(root, {recursive: true, force: true}));

    test('restores defaults on deletion and detects atomic replacement and recreation', async () => {
        const defaults = await readSnapshot(root);
        await fs.writeFile(file, '{"mainWindow":"demo.App"}');
        const initial = await readSnapshot(root);
        assert.notStrictEqual(initial.key, defaults.key);
        await fs.writeFile(file + '.tmp', '{"launcherArgs":["/cmd","first"]}');
        await fs.rename(file + '.tmp', file);
        assert.notStrictEqual((await readSnapshot(root)).key, initial.key);
        await fs.unlink(file);
        assert.deepStrictEqual(await readSnapshot(root), defaults);
        await fs.writeFile(file, '{"mainWindow":"demo.App"}');
        assert.deepStrictEqual(await readSnapshot(root), initial);
    });

    test('compares effective ordered paths and ignores formatting and overridden screen dimensions', async () => {
        await fs.writeFile(file, '{"classpath":["a.jar","b.jar"]}');
        const before = await readSnapshot(root);
        await fs.writeFile(file, JSON.stringify({additionalClasspath: ['./a.jar', 'b.jar', 'a.jar'],
            launcherArgs: ['/scr', '320x480x32'], extra: true}, null, 4));
        assert.strictEqual((await readSnapshot(root)).key, before.key);
        for (const paths of [['b.jar', 'a.jar'], ['a.jar'], []]) {
            await fs.writeFile(file, JSON.stringify({additionalClasspath: paths}));
            assert.notStrictEqual((await readSnapshot(root)).key, before.key);
        }
    });

    test('returns actionable diagnostics after invalid or escaped duplicate edits', async () => {
        for (const raw of ['{', '{"a":1,"a":2}', '{"a":1,"\\u0061":2}']) {
            await fs.writeFile(file, raw);
            const result = await readSnapshot(root);
            assert.ok('error' in result && result.error.includes('totalcross-preview.json'));
        }
    });
});
