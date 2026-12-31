/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as path from 'path';
import * as assert from 'assert';
import {configurationClassPath, mainWindowCandidates, normalizeConfiguration, parsePreviewConfiguration} from '../../preview-config';

suite('Preview configuration', () => {
    test('rejects duplicate names even after JSON unescaping', () => {
        for (const input of [
            '{"additionalClasspath":["missing.jar"],"additionalClasspath":[]}',
            String.raw`{"additionalClasspath":["x.jar"],"additionalClassp\u0061th":[]}`,
            '{"metadata":{"a":1,"a":2}}'
        ]) assert.throws(() => parsePreviewConfiguration(input), /duplicate object key/);
    });

    test('requires a root object and accepts one UTF-8 BOM', () => {
        for (const input of ['[]', 'null', '"x"', 'true', '42']) {
            assert.throws(() => parsePreviewConfiguration(input), /expected a JSON object/);
        }
        assert.deepStrictEqual(parsePreviewConfiguration('\uFEFF{"classpath":["x.jar"]}').classpath, ['x.jar']);
    });

    test('keeps nested scopes separate and skips JSON-like text in values', () => {
        const text = 'a "quoted" string } { "classpath": [1] \\';
        const input = {classpath: [text], nested: [{classpath: []}, {classpath: []}]};
        assert.deepStrictEqual(parsePreviewConfiguration(JSON.stringify(input)).classpath, [text]);
    });

    test('matches tooling-core for launcher types, Unicode and nested values', () => {
        assert.throws(() => parsePreviewConfiguration('{"mainWindow":42}'), /mainWindow/);
        assert.throws(() => parsePreviewConfiguration('{"launcherArgs":["x",1]}'), /launcherArgs/);
        assert.throws(() => parsePreviewConfiguration(String.raw`{"classpath":["\ud800.jar"]}`), /unpaired/);
        assert.deepStrictEqual(parsePreviewConfiguration('{"label":"}","classpath":["🚀.jar"]}').classpath, ['🚀.jar']);
        const nested = (n: number) => '{"x":' + '['.repeat(n) + '0' + ']'.repeat(n) + '}';
        assert.doesNotThrow(() => parsePreviewConfiguration(nested(127)));
        assert.throws(() => parsePreviewConfiguration(nested(128)), /too deeply nested/);
        assert.throws(() => parsePreviewConfiguration('\uFEFF\uFEFF{}'));
    });

    test('preserves unknown fields while normalizing canonical values', () => {
        const configuration = normalizeConfiguration({futureSetting: true, mainWindow: 'demo.App', launcherArgs: ['width', 360], classpath: ['lib']});
        assert.strictEqual(configuration.futureSetting, true);
        assert.deepStrictEqual(configuration.launcherArgs, ['width']);
        assert.deepStrictEqual(configuration.classpath, ['lib']);
    });

    test('merges canonical and legacy classpath inputs relative to the workspace', () => {
        const configuration = normalizeConfiguration({classpath: ['lib'], classOutputPaths: ['build/classes'], resourcePaths: ['src/main/resources']});
        assert.deepStrictEqual(configurationClassPath(configuration, '/tmp/project'), [
            '/tmp/project/lib', '/tmp/project/build/classes', '/tmp/project/src/main/resources'
        ]);
    });

    test('keeps additional JARs and resolves JSON escapes exactly once in tooling order', () => {
        const input = JSON.parse(String.raw`{"classpath":["app"],"additionalClasspath":["SDK [a\u00e7\u00e3o]/x.jar","app"," "],"dependencyPaths":["lib\\new.jar"]}`);
        const root = path.resolve('project');
        assert.deepStrictEqual(configurationClassPath(normalizeConfiguration(input), root), [
            path.resolve(root, 'app'), path.resolve(root, 'SDK [ação]/x.jar'), path.resolve(root, 'lib\\new.jar')
        ]);
    });

    test('rejects malformed path lists instead of silently dropping dependencies', () => {
        for (const key of ['classpath', 'additionalClasspath', 'classOutputPaths', 'resourcePaths', 'dependencyPaths']) {
            for (const value of ['missing.jar', ['file.jar', 2], null]) {
                assert.throws(() => normalizeConfiguration({[key]: value}), new RegExp(key));
            }
        }
    });

    test('prefers MainWindow classes referenced by TotalCrossApplication.run', () => {
        const candidates = mainWindowCandidates([
            {file: '/tmp/App.java', text: 'package demo; class App extends MainWindow {}'},
            {file: '/tmp/Run.java', text: 'class Run { void go() { TotalCrossApplication.run(App.class); } }'}
        ]);
        assert.deepStrictEqual(candidates, [{className: 'demo.App', file: '/tmp/App.java', preferred: true}]);
    });
});
