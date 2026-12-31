/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

// Run after npm run compile with node --test tests/preview-session.cjs.
// Isolate the extension host and hold asynchronous boundaries open deterministically.
const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const Module = require('node:module');
const {setTimeout: pause} = require('node:timers/promises');

async function until(condition) {
    for (let i = 0; i < 200; i++) {
        if (condition()) return;
        await pause(10);
    }
    assert.fail('Timed out waiting for ' + condition);
}

function barrier() {
    let release;
    const wait = new Promise(resolve => { release = resolve; });
    return {wait, release};
}

test('session follows only its own configuration, even during competing operations', async t => {
    const root = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-session-'));
    const file = path.join(root, 'totalcross-preview.json');
    const uri = {fsPath: root, toString: () => root};
    const folder = {uri};
    const subscriptions = new Set();
    let mode = 'auto', watcher, build, discovery, startup, save, latest, lastError;
    const starts = [], live = new Set(), models = [];
    class Disposable {
        constructor(dispose) { this.dispose = dispose; }
    }
    const listen = fn => {
        subscriptions.add(fn);
        return new Disposable(() => subscriptions.delete(fn));
    };
    const api = {
        Disposable, Uri: {file: fsPath => ({fsPath})},
        RelativePattern: class { constructor(base, pattern) { this.base = base; this.pattern = pattern; } },
        workspace: {
            isTrusted: true, getWorkspaceFolder: () => folder,
            getConfiguration: () => ({get: (key, fallback) => key === 'compilationMode' ? mode : fallback}),
            onDidSaveTextDocument(fn) { save = fn; return listen(fn); },
            createFileSystemWatcher(pattern) {
                assert.equal(pattern.base, folder);
                assert.equal(pattern.pattern, 'totalcross-preview.json');
                return watcher = {
                    onDidChange(fn) { this.change = fn; }, onDidCreate(fn) { this.create = fn; },
                    onDidDelete(fn) { this.delete = fn; }, dispose() { this.disposed = true; }
                };
            }
        },
        window: {onDidChangeActiveTextEditor: listen},
        commands: {executeCommand: async name => name === 'java.project.build' ? build.wait : undefined}
    };
    const panel = {visible: true, onDidDispose() {}, dispose() {}};
    class Worker {
        async start(jar, model, flags, main, args, id) {
            this.alive = true;
            live.add(this);
            starts.push({main, args, model});
            if (startup) await startup.wait;
        }
        async stop() { live.delete(this); this.alive = false; }
        async show() {}
    }
    const doubles = {
        vscode: api,
        './preview-view': {PreviewView: class {
            begin(id, workspace, name) { latest = name; lastError = undefined; }
            note(text, problem) { if (problem) lastError = text; }
            dispose() {}
        }},
        './preview-worker': {PreviewWorker: Worker},
        './output-observer': {CompilationError: class extends Error {}, checkOutput: async () => {}, observeOutputs: () => listen(() => {})},
        './preview-config': {...loadConfig(), discoverMainWindowCandidates: async () => [{className: 'App', file: 'App.java'}]},
        './ide-model': {watchModel: (_, fn) => listen(fn), resolveIdeModel: async (_, paths) => {
            models.push(paths);
            if (discovery) await discovery.wait;
            if (paths.some(p => p.endsWith('missing.jar'))) throw Error('Missing runtime JAR');
            if (paths.some(p => p.endsWith('other-sdk.jar'))) throw Error('Conflicting TotalCross SDK');
            return {outputs: ['bin'], sources: [], classpath: paths};
        }}
    };
    function loadConfig() {
        const load = Module._load;
        Module._load = function(name, ...args) { return name === 'vscode' ? api : load.call(this, name, ...args); };
        try { return require('../out/preview-config'); } finally { Module._load = load; }
    }
    const load = Module._load;
    Module._load = function(name, ...args) { return doubles[name] || load.call(this, name, ...args); };
    let manager;
    try {
        const {PreviewManager} = require('../out/preview-commands');
        manager = new PreviewManager('fixture', {appendLine() {}});
    } finally { Module._load = load; }
    t.after(async () => { await manager.stop(); await fs.rm(root, {force: true, recursive: true}); });
    const start = () => manager.start(panel, {workspace: undefined});
    api.workspace.workspaceFolders = [folder];
    const write = async (value, event = 'change') => {
        await fs.writeFile(file, typeof value === 'string' ? value : JSON.stringify(value));
        if (event) watcher[event]({fsPath: file});
    };
    const launched = name => until(() => starts.at(-1)?.main === name && live.size === 1);
    await start();
    await launched('App');
    watcher.change({fsPath: path.join(root, 'other', 'totalcross-preview.json')});
    await write('{', 'create');
    await write({mainWindow: 'Second', additionalClasspath: ['a.jar']});
    save({uri: {fsPath: file}});
    await launched('Second');
    await write(' { "additionalClasspath": ["./a.jar"], "mainWindow": "Second" } ');
    await pause(180);
    assert.equal(models.length, 2);
    assert.deepEqual(starts.at(-1).model.classpath, [path.join(root, 'a.jar')]);
    await fs.unlink(file);
    watcher.delete({fsPath: file});
    await launched('App');
    assert.deepEqual(starts.at(-1).model.classpath, []);
    await write({launcherArgs: ['/cmd', 'test']}, 'create');
    await until(() => starts.at(-1).args.includes('test'));
    for (const [raw, reason] of [
        [{additionalClasspath: ['missing.jar']}, 'Missing runtime JAR'],
        [{classpath: ['other-sdk.jar']}, 'Conflicting TotalCross SDK'],
        ['{"x":1,"x":2}', 'duplicate object key'], ['{"x":1,"\\u0078":2}', 'duplicate object key']
    ]) {
        await write(raw);
        await until(() => lastError?.includes(reason) && !live.size);
        await write({});
        await launched('App');
    }
    await write({mainWindow: 'Explicit'}, null);
    await manager.refresh();
    await launched('Explicit');

    discovery = barrier();
    const count = models.length;
    await write({mainWindow: 'Obsolete'});
    await until(() => models.length > count);
    await write('{');
    await until(() => lastError?.includes('totalcross-preview.json'));
    discovery.release();
    discovery = undefined;
    await write({mainWindow: 'Current'});
    await launched('Current');
    assert.ok(!starts.some(s => s.main === 'Obsolete'));
    startup = barrier();
    await write({mainWindow: 'Starting'});
    await launched('Starting');
    await write({mainWindow: 'Newer'});
    await until(() => !live.size);
    startup.release();
    startup = undefined;
    await launched('Newer');
    build = barrier();
    const pending = manager.build();
    panel.visible = false;
    await write({mainWindow: 'Hidden'});
    await launched('Hidden');
    build.release(1);
    await pending;
    assert.equal(latest, 'Hidden');
    assert.equal(starts.filter(s => s.main === 'Hidden').length, 1);
    mode = 'manual';
    await write({mainWindow: 'Manual'});
    await until(() => !live.size && lastError?.includes('Refresh'));
    await manager.refresh();
    await launched('Manual');
    await write('{');
    await until(() => !live.size && lastError?.includes('totalcross-preview.json'));
    await write({mainWindow: 'Repaired'});
    await until(() => lastError?.includes('Refresh'));
    assert.equal(live.size, 0);
    await manager.refresh();
    await launched('Repaired');
    await write({mainWindow: 'Cancelled'});
    await manager.stop();
    assert.ok(watcher.disposed);
    assert.equal(subscriptions.size, 0);
    await write({mainWindow: 'Closed'}, null);
    await pause(150);
    assert.equal(live.size, 0);
    await start();
    await launched('Closed');
    await manager.stop();
    assert.equal(subscriptions.size, 0);
    assert.equal(live.size, 0);
});
