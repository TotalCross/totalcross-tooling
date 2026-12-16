/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import * as assert from 'assert';
import {promises as fs} from 'fs';
import * as os from 'os';
import * as path from 'path';
import {listProjectCandidates, resolveProject} from '../../project-discovery';

suite('Project discovery', () => {
    test('recognizes Gradle projects without wrappers and identifies plugin configuration', async () => {
        const root = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-discovery-gradle-'));
        try {
            await fs.writeFile(path.join(root, 'settings.gradle.kts'), "rootProject.name = \"sample\"");
            await fs.writeFile(path.join(root, 'build.gradle.kts'), "dependencies { implementation(\"com.totalcross:totalcross-sdk:7.3.0\") }\nplugins { id(\"com.totalcross.application\") }");
            const result = await resolveProject({workspaceFolders: [root], platform: "linux", searchPath: ""});
            assert.ok(result);
            assert.equal(result?.buildTool, 'gradle');
            assert.equal(result?.sdkPresent, true);
            assert.equal(result?.sdkVersion, '7.3.0');
            assert.equal(result?.totalcrossPlugin, true);
            assert.equal(result?.packagingAvailable, false);
        } finally { await fs.rm(root, {recursive: true, force: true}); }
    });

    test('finds bounded nested projects and chooses editor project over workspace root', async () => {
        const root = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-discovery-nested-'));
        try {
            const app = path.join(root, 'apps', 'mobile');
            await fs.mkdir(app, {recursive: true});
            await fs.writeFile(path.join(root, 'pom.xml'), '<project/>');
            await fs.writeFile(path.join(app, 'pom.xml'), '<project><dependencies><dependency><groupId>com.totalcross</groupId><artifactId>totalcross-sdk</artifactId><version>7.3.0</version></dependency></dependencies></project>');
            const candidates = await listProjectCandidates([root]);
            assert.equal(candidates.length, 2);
            assert.equal(candidates[1].moduleRoot, app);
            const active = await resolveProject({activeEditorUri: path.join(app, 'src', 'Main.java'), workspaceFolders: [root]});
            assert.equal(active?.moduleRoot, app);
            assert.equal(active?.root, root);
            assert.equal(active?.resolution, 'active-editor');
        } finally { await fs.rm(root, {recursive: true, force: true}); }
    });

    test('does not confuse plain Maven SDK use with native packaging support', async () => {
        const root = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-discovery-maven-'));
        try {
            await fs.writeFile(path.join(root, 'pom.xml'), '<project><dependencies><dependency><groupId>com.totalcross</groupId><artifactId>totalcross-sdk</artifactId><version>7.3.0</version></dependency></dependencies></project>');
            const result = await resolveProject({projectUri: root, workspaceFolders: [root]});
            assert.equal(result?.buildTool, 'maven');
            assert.equal(result?.previewAvailable, true);
            assert.equal(result?.totalcrossPlugin, false);
            assert.equal(result?.packagingAvailable, false);
        } finally { await fs.rm(root, {recursive: true, force: true}); }
    });
    test('uses a complete root wrapper for a selected module and rejects the wrong OS', async () => {
        const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-wrap-'));
        try {
            const app = path.join(dir, 'app');
            await fs.mkdir(app);
            await fs.writeFile(path.join(dir, 'settings.gradle'), "include 'app'");
            await fs.writeFile(path.join(app, 'build.gradle'), "plugins { id 'com.totalcross.application' }");
            const options = {workspaceFolders: [dir], projectUri: app, platform: 'darwin' as const, searchPath: ''};
            await fs.writeFile(path.join(dir, 'gradlew.bat'), 'test');
            assert.equal((await resolveProject(options))?.packagingAvailable, false);
            const script = path.join(dir, 'gradlew');
            await fs.writeFile(script, 'test', {mode: 0o600});
            if (process.platform !== 'win32') assert.match((await resolveProject(options))!.warning!, /not executable/);
            await fs.chmod(script, 0o700);
            assert.equal((await resolveProject(options))?.packagingAvailable, false);
            await fs.mkdir(path.join(dir, 'gradle/wrapper'), {recursive: true});
            for (const ext of ['properties', 'jar']) await fs.writeFile(path.join(dir, 'gradle/wrapper/gradle-wrapper.' + ext), 'test');
            const found = await resolveProject(options);
            assert.equal(found?.executable, script);
            assert.equal(found?.moduleRoot, app);
            assert.equal((await resolveProject({...options, platform: 'win32'}))?.executable, script + '.bat');
            assert.equal(await resolveProject({...options, projectUri: os.tmpdir()}), undefined);
            assert.equal((await resolveProject({...options, projectUri: undefined, pickProject: async list => list[1]}))?.moduleRoot, app);
        } finally { await fs.rm(dir, {recursive: true, force: true}); }
    });

    test('requires an active Maven binding and resolves local tools across workspace roots', async () => {
        const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'tc-maven-'));
        try {
            const app = path.join(dir, 'app');
            await fs.mkdir(app);
            await fs.writeFile(path.join(dir, 'mvn'), 'test', {mode: 0o700});
            const plugin = '<plugins><plugin><groupId>com.totalcross</groupId><artifactId>totalcross-maven-plugin</artifactId>' +
                '<executions><execution><phase>package</phase><goals><goal>package</goal></goals></execution></executions></plugin></plugins>';
            const options = {workspaceFolders: [dir, app], activeEditorUri: app, searchPath: dir, platform: 'linux' as const};
            for (const [index, body] of ['<pluginManagement>' + plugin + '</pluginManagement>', plugin.replace('package','verify'), plugin].entries()) {
                await fs.writeFile(path.join(app, 'pom.xml'), '<project><build><directory>custom</directory>' + body + '</build></project>');
                const project = await resolveProject(options);
                assert.equal(project?.workspaceFolder, app);
                assert.equal(project?.packagingAvailable, index === 2);
                assert.ok(project?.artifactRoots.includes(path.join(app, 'custom/install/linux_arm')));
            }
        } finally { await fs.rm(dir, {recursive: true, force: true}); }
    });
});
