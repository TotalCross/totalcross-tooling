/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */
import * as assert from 'assert';
import {promises as fs} from 'fs';
import * as os from 'os';
import * as path from 'path';
import {checkProjectIdentity, inspectPreviewSdk, runtimePaths, sdkChanged} from '../../preview-sdk';

suite('Preview SDK identity', () => {
    test('uses the worker order including configured archives and module paths', () => {
        const model = {outputs: ['classes'], classpath: ['lib', 'classes', 'configured'], modulepath: ['lib', 'sdk']};
        assert.deepStrictEqual(runtimePaths(model), ['classes', 'lib', 'configured', 'sdk']);
    });

    test('checks available Maven coordinates without guessing from Gradle cache paths', () => {
        const sdk = {version: '7.4.0-SNAPSHOT', file: path.resolve('renamed.jar'), stamp: ''};
        const check = (attributes: Record<string, string>) =>
            checkProjectIdentity(sdk, [{path: sdk.file, attributes}], process.cwd());
        check({gradle_used_by_scope: 'main,test'});
        check({'maven.groupId': 'com.totalcross', 'maven.artifactId': 'totalcross-sdk', 'maven.version': sdk.version});
        for (const key of ['groupId', 'artifactId', 'version']) {
            assert.throws(() => check({['maven.' + key]: 'other'}), /metadata disagrees/);
        }
    });

    test('rejects ambiguous runtime path separators before launching Java', async () => {
        for (const separator of [path.delimiter, '\n', '\0']) {
            await assert.rejects(inspectPreviewSdk('not-a-jdk', ['a' + separator + 'b']), /Invalid runtime path/);
        }
    });

    test('rejects a renamed invalid archive with a recovery action', async () => {
        const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'sdk probe '));
        try {
            const jar = path.join(dir, 'totalcross-sdk-7.4.0.jar');
            await fs.writeFile(jar, 'invalid');
            await assert.rejects(inspectPreviewSdk('java', [jar]), /Unreadable runtime JAR.*Restore or rebuild/);
        } finally { await fs.rm(dir, {recursive: true}); }
    });

    test('invalidates removed or replaced SDK files', async () => {
        const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'sdk change '));
        try {
            const file = path.join(dir, 'sdk.jar');
            await fs.writeFile(file, 'a');
            const s = await fs.stat(file);
            const sdk = {file, version: '7.3.1', stamp: [s.dev, s.ino, s.size, s.mtimeMs, s.ctimeMs].join('/')};
            assert.strictEqual(await sdkChanged(sdk), false);
            await fs.writeFile(file, 'different');
            assert.strictEqual(await sdkChanged(sdk), true);
            await fs.unlink(file);
            assert.strictEqual(await sdkChanged(sdk), true);
        } finally { await fs.rm(dir, {recursive: true}); }
    });
});
