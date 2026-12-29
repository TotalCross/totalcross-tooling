/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

'use strict';

const {execFileSync} = require('child_process');
const crypto = require('crypto');
const fs = require('fs/promises');
const os = require('os');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const TOOLING_ROOT = path.resolve(ROOT, '..', 'tooling-java');
const output = path.resolve(ROOT, process.argv[2] || 'totalcross-preview.vsix');
const epoch = new Date('1980-01-01T00:00:00.000Z');

function xml(value) {
    return String(value).replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

async function copy(source, target) {
    await fs.mkdir(path.dirname(target), {recursive: true});
    await fs.cp(source, target, {recursive: true, dereference: true});
}

async function present(file) {
    try { await fs.access(file); return true; } catch (_) { return false; }
}

async function copyRuntimePackage(name, sourceRoot, extensionRoot, copied) {
    const source = path.join(sourceRoot, 'node_modules', ...name.split('/'));
    if (!(await present(source))) {
        throw new Error(`Runtime dependency ${name} is missing below ${sourceRoot}`);
    }
    const target = path.join(extensionRoot, 'node_modules', ...name.split('/'));
    if (copied.has(target)) { return; }
    copied.add(target);
    await copy(source, target);
    const manifest = JSON.parse(await fs.readFile(path.join(source, 'package.json'), 'utf8'));
    const dependencies = {...manifest.dependencies, ...manifest.optionalDependencies};
    for (const dependency of Object.keys(dependencies).sort()) {
        if (await present(path.join(source, 'node_modules', ...dependency.split('/')))) {
            await copyRuntimePackage(dependency, source, extensionRoot, copied);
        } else if (await present(path.join(ROOT, 'node_modules', ...dependency.split('/')))) {
            await copyRuntimePackage(dependency, ROOT, extensionRoot, copied);
        }
    }
}

async function buildCompanion(extensionRoot) {
    const version = require('../package.json').contributes.configuration.properties['totalcross.gradlePluginVersion'].default;
    let source = process.env.TOTALCROSS_COMPANION_JAR;
    const expected = process.env.TOTALCROSS_COMPANION_SHA256;
    if (expected !== undefined && (!source || !/^[a-f0-9]{64}$/.test(expected))) {
        throw new Error('A pinned companion requires an explicit JAR and a lowercase SHA-256.');
    }
    if (!source) {
        const wrapper = process.platform === 'win32' ? 'gradlew.bat' : './gradlew';
        execFileSync(wrapper, ['--max-workers=2', ':tooling-cli:fatJar'], {cwd: TOOLING_ROOT, stdio: 'inherit'});
        const libraries = path.join(TOOLING_ROOT, 'tooling-cli', 'build', 'libs');
        source = path.join(libraries, `tooling-cli-${version}-all.jar`);
    }
    const metadata = execFileSync('unzip', ['-p', source, 'META-INF/MANIFEST.MF'], {encoding: 'utf8'});
    if (!metadata.split(/\r?\n/).includes(`Implementation-Version: ${version}`)) {
        throw new Error(`Expected TotalCross companion version ${version}`);
    }
    const target = path.join(extensionRoot, 'companion', 'totalcross-tooling.jar');
    await copy(source, target);
    const sha256 = crypto.createHash('sha256').update(await fs.readFile(target)).digest('hex');
    if (expected !== undefined && sha256 !== expected) {
        throw new Error('The staged companion differs from the pinned distribution CLI.');
    }
    await fs.writeFile(path.join(extensionRoot, 'companion', 'totalcross-tooling.sha256'), `${sha256}  totalcross-tooling.jar\n`);
}

async function pruneDependencyTests(root) {
    const excluded = new Set(['test', 'tests', '__tests__', 'fixtures', 'examples', '.github']);
    async function visit(directory) {
        for (const entry of await fs.readdir(directory, {withFileTypes: true})) {
            const target = path.join(directory, entry.name);
            if (entry.isDirectory() && excluded.has(entry.name)) {
                await fs.rm(target, {recursive: true, force: true});
            } else if (entry.isDirectory()) {
                await visit(target);
            }
        }
    }
    await visit(root);
    // The universal VSIX uses ssh2's JavaScript fallbacks on every platform.
    // Remove only local node-gyp outputs from the private staging copy.
    for (const dir of ['cpu-features/build', 'ssh2/lib/protocol/crypto/build']) {
        await fs.rm(path.join(root, dir), {recursive: true, force: true});
    }
    // Deployment uses password/keyboard authentication and never invokes Windows Pageant.
    await fs.rm(path.join(root, 'ssh2/util/pagent.exe'), {force: true});
    // Build-time test inputs only. Keep runtime modules and third-party notices.
    for (const file of [
        'cpu-features/deps/cpu_features/cmake/googletest.CMakeLists.txt.in',
        'cpu-features/deps/cpu_features/ndk_compat/ndk-compat-test.c',
        'cpu-features/deps/cpu_features/scripts/test_integration.sh',
        'safer-buffer/tests.js', 'xml-js/bin/test.json', 'xml-js/bin/test.xml', 'xml-js/types/xml-js-tests.ts'
    ]) await fs.rm(path.join(root, file), {force: true});
}

async function pruneExtensionOutput(extensionRoot) {
    const output = path.join(extensionRoot, 'out');
    const source = path.join(ROOT, 'src');
    await fs.rm(path.join(output, 'test'), {recursive: true, force: true});
    for (const relative of await filesBelow(output)) {
        const target = path.join(output, relative);
        if (relative.endsWith('.map')) {
            await fs.rm(target, {force: true});
            continue;
        }
        if (relative.endsWith('.js')) {
            const sourceFile = path.join(source, relative.replace(/\.js$/, '.ts'));
            if (!(await present(sourceFile))) { await fs.rm(target, {force: true}); }
            else {
                const contents = await fs.readFile(target, 'utf8');
                await fs.writeFile(target, contents.replace(/^\s*\/\/# sourceMappingURL=.*(?:\r?\n|$)/gm, ''));
            }
        }
    }
}

async function filesBelow(root, relative = '') {
    const entries = await fs.readdir(path.join(root, relative), {withFileTypes: true});
    const files = [];
    for (const entry of entries.sort((left, right) => left.name.localeCompare(right.name))) {
        const child = path.join(relative, entry.name);
        if (entry.isDirectory()) { files.push(...await filesBelow(root, child)); }
        else if (entry.isFile()) { files.push(child); }
    }
    return files;
}

async function normalizeTimes(root) {
    for (const relative of await filesBelow(root)) {
        await fs.utimes(path.join(root, relative), epoch, epoch);
    }
}

function manifest(extension) {
    return `<?xml version="1.0" encoding="utf-8"?>\n<PackageManifest Version="2.0.0" xmlns="http://schemas.microsoft.com/developer/vsx-schema/2011">\n  <Metadata>\n    <Identity Language="en-US" Id="${xml(extension.name)}" Version="${xml(extension.version)}" Publisher="${xml(extension.publisher)}" />\n    <DisplayName>${xml(extension.displayName)}</DisplayName>\n    <Description xml:space="preserve">${xml(extension.description)}</Description>\n    <Categories>${xml((extension.categories || []).join(','))}</Categories>\n    <Properties>\n      <Property Id="Microsoft.VisualStudio.Code.Engine" Value="${xml(extension.engines.vscode)}" />\n      <Property Id="Microsoft.VisualStudio.Code.ExtensionDependencies" Value="${xml((extension.extensionDependencies || []).join(','))}" />\n      <Property Id="Microsoft.VisualStudio.Code.PreRelease" Value="true" />\n      <Property Id="Microsoft.VisualStudio.Code.ExecutesCode" Value="true" />\n    </Properties>\n    <License>extension/LICENSE.txt</License>\n    <Icon>extension/icon.png</Icon>\n  </Metadata>\n  <Installation><InstallationTarget Id="Microsoft.VisualStudio.Code"/></Installation>\n  <Dependencies/>\n  <Assets>\n    <Asset Type="Microsoft.VisualStudio.Code.Manifest" Path="extension/package.json" Addressable="true" />\n    <Asset Type="Microsoft.VisualStudio.Services.Content.Details" Path="extension/readme.md" Addressable="true" />\n    <Asset Type="Microsoft.VisualStudio.Services.Content.Changelog" Path="extension/changelog.md" Addressable="true" />\n    <Asset Type="Microsoft.VisualStudio.Services.Content.License" Path="extension/LICENSE.txt" Addressable="true" />\n    <Asset Type="Microsoft.VisualStudio.Services.Icons.Default" Path="extension/icon.png" Addressable="true" />\n  </Assets>\n</PackageManifest>\n`;
}

async function main() {
    const extension = JSON.parse(await fs.readFile(path.join(ROOT, 'package.json'), 'utf8'));
    const staging = await fs.mkdtemp(path.join(os.tmpdir(), 'totalcross-vsix-'));
    try {
        const extensionRoot = path.join(staging, 'extension');
        for (const [source, target] of [
            ['package.json', 'package.json'], ['README.md', 'readme.md'], ['CHANGELOG.md', 'changelog.md'],
            ['LICENSE', 'LICENSE.txt'], ['NOTICE', 'NOTICE'], ['AUTHORS.md', 'AUTHORS.md'], ['icon.png', 'icon.png'],
            ['out', 'out'], ['resources', 'resources']
        ]) {
            await copy(path.join(ROOT, source), path.join(extensionRoot, target));
        }
        await pruneExtensionOutput(extensionRoot);
        const copied = new Set();
        for (const dependency of Object.keys(extension.dependencies || {}).sort()) {
            await copyRuntimePackage(dependency, ROOT, extensionRoot, copied);
        }
        await pruneDependencyTests(path.join(extensionRoot, 'node_modules'));
        await buildCompanion(extensionRoot);
        await fs.writeFile(path.join(staging, 'extension.vsixmanifest'), manifest(extension));
        await fs.writeFile(path.join(staging, '[Content_Types].xml'), '<?xml version="1.0" encoding="utf-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="json" ContentType="application/json"/><Default Extension="vsixmanifest" ContentType="text/xml"/><Default Extension="png" ContentType="image/png"/></Types>');
        await normalizeTimes(staging);
        await fs.rm(output, {force: true});
        const files = await filesBelow(staging);
        execFileSync('zip', ['-X', '-q', output, '-@'], {cwd: staging, input: `${files.join('\n')}\n`});
    } finally {
        await fs.rm(staging, {recursive: true, force: true});
    }
}

main().catch((error) => {
    console.error(error instanceof Error ? error.stack : String(error));
    process.exitCode = 1;
});
