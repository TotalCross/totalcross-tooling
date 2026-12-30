/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */
import * as vscode from 'vscode';
import {promises as fs} from 'fs';
import {createHash} from 'crypto';
import * as path from 'path';

export interface IdeModel {
    root: string;
    java: string;
    classpath: string[];
    modulepath: string[];
    outputs: string[];
    sources: string[];
    resources: string[];
    automatic: boolean;
    reason?: string;
}
type JavaApi = { serverRunning?: () => Promise<unknown>; isTestFile?: (uri: string) => Promise<boolean>; serverReady?: () => Promise<unknown>; getProjectSettings: (uri: string, keys: string[]) => Promise<Record<string, unknown>>; getClasspaths: (uri: string, options: { scope: string }) => Promise<unknown> };
const key = (name: string) => `org.eclipse.jdt.ls.core.${name}`;
const resolvePaths = (root: string, value: unknown): string[] => Array.isArray(value) ? [...new Set(value.filter((x): x is string => typeof x === 'string').map(x => path.resolve(root, x)))] : [];

// Central 7.3.0 and Packages run 52668610488, artifact 18207580816.
// Keep the byte check independent of the filename and local Maven cache.
export function isQualifiedPreviewSdk(sha256: string): boolean {
    return sha256 === 'c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6'
        || sha256 === 'ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241';
}

export async function resolveIdeModel(uri: vscode.Uri): Promise<IdeModel> {
    const root = vscode.workspace.getWorkspaceFolder(uri)?.uri.fsPath ?? path.dirname(uri.fsPath);
    const ext = vscode.extensions.getExtension<JavaApi>('redhat.java');
    const fallback = (reason: string): IdeModel => ({ root, java: 'java', classpath: [], modulepath: [], outputs: [], sources: [], resources: [], automatic: false, reason });
    if (!ext) return fallback('Red Hat Java extension is not installed.');
    try {
        const api = (ext.isActive ? ext.exports : await ext.activate()) as JavaApi;
        if (vscode.workspace.getConfiguration('java', uri).get('server.launchMode') === 'LightWeight') {
            return fallback('Java is in Lightweight mode. Open a Standard Java project to resolve runtime classes.');
        }
        let timeout: NodeJS.Timeout | undefined;
        try {
            await Promise.race([api.serverReady?.() ?? api.serverRunning?.(), new Promise((_, reject) => {
                timeout = setTimeout(() => reject(Error('Java is still importing. Retry Preview when ready.')), 60000);
            })]);
        } finally { clearTimeout(timeout); }
        if (await api.isTestFile?.(uri.toString())) return fallback('Select a production Java source file.');

        const settingsKeys = ['sourcePaths', 'outputPath', 'classpathEntries', 'vm.location', 'natureIds'].map(key)
            .concat(['source', 'compliance', 'codegen.targetPlatform'].map(x => `org.eclipse.jdt.core.compiler.${x}`));
        const [settings, classpathResult] = await Promise.all([api.getProjectSettings(uri.toString(), settingsKeys), api.getClasspaths(uri.toString(), { scope: 'runtime' })]);
        const entries = Array.isArray(settings[key('classpathEntries')]) ? settings[key('classpathEntries')] as Array<Record<string, unknown>> : [];
        const outputs: string[] = [], sources: string[] = [], resources: string[] = [];
        const tests = new Set<string>();
        let bsp = false;
        for (const entry of entries) {
            const attrs = (entry.attributes && typeof entry.attributes === 'object' ? entry.attributes : {}) as Record<string, unknown>;
            if (attrs.test === 'true' || attrs.test === true) {
                if (typeof entry.output === 'string') tests.add(path.resolve(entry.output));
                continue;
            }
            if (attrs['gradle.buildServer'] === 'true') bsp = true;
            if (typeof entry.path === 'string' && entry.kind === 3) {
                const source = path.resolve(entry.path);
                sources.push(source);
                if (attrs.resource === 'true' || /resources?$/i.test(source)) resources.push(source);
                if (typeof entry.output === 'string') outputs.push(path.resolve(entry.output));
            }
        }
        const configuredOutput = settings[key('outputPath')];
        if (!outputs.length && typeof configuredOutput === 'string') outputs.push(path.resolve(configuredOutput));
        const cpObject = classpathResult && typeof classpathResult === 'object' ? classpathResult as Record<string, unknown> : {};
        const cp = Array.isArray(classpathResult) ? classpathResult : cpObject.classpaths;
        const classpath = resolvePaths(root, cp).filter(file => !tests.has(file) || outputs.includes(file));
        const modulepath = resolvePaths(root, cpObject.modulepaths);
        const javaHome = settings[key('vm.location')];
        if (typeof javaHome !== 'string' || !javaHome) return fallback('Select a project JDK in Java runtime settings.');
        const java = path.join(javaHome, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
        const sdk = [...new Set([...classpath, ...modulepath])].filter(file => /^totalcross-sdk-.*[.]jar$/.test(path.basename(file)));
        if (sdk.length !== 1 || !outputs.length) return fallback('Wait for Java import and check for exactly one TotalCross SDK dependency.');
        const digest = createHash('sha256').update(await fs.readFile(sdk[0])).digest('hex');
        if (!isQualifiedPreviewSdk(digest)) {
            return fallback('Unrecognized TotalCross SDK. Use the verified 7.3.0 or 7.3.1 JAR for this preview.');
        }
        for (const entry of classpath) {
            if (!entry.endsWith('.jar') && (await fs.stat(entry).catch(() => undefined))?.isDirectory()) outputs.push(entry);
        }
        const autoBuild = vscode.workspace.getConfiguration('java', uri).get<boolean>('autobuild.enabled', true);
        const automatic = autoBuild && !bsp;
        const reason = bsp ? 'Gradle Build Server: use Build project or follow an existing gradlew classes --continuous run.'
            : !autoBuild ? 'Java autobuild is off. Use Build project or compile externally.' : undefined;
        return {root, java, classpath, modulepath, outputs: [...new Set(outputs)], sources: [...new Set(sources)],
            resources: [...new Set(resources)], automatic, reason};
    } catch (error) {
        return fallback(`Could not resolve Red Hat Java project model: ${String(error)}`);
    }
}

export function watchModel(invalidate: () => void): vscode.Disposable {
    let disposed = false;
    const subscriptions: vscode.Disposable[] = [
        vscode.workspace.onDidChangeConfiguration(e => { if (e.affectsConfiguration('java')) invalidate(); }),
        vscode.workspace.onDidSaveTextDocument(doc => { if (/\.(pom\.xml|gradle|gradle\.kts|xml|properties)$/.test(doc.fileName)) invalidate(); }),
        vscode.workspace.onDidChangeConfiguration(e => { if (e.affectsConfiguration('totalcross.livePreview')) invalidate(); })
    ];
    const ext = vscode.extensions.getExtension<JavaApi>('redhat.java');
    if (ext) void (ext.isActive ? Promise.resolve(ext.exports) : ext.activate()).then((api: any) => {
        if (disposed) return;
        for (const name of ['onDidClasspathUpdate', 'onDidProjectsImport', 'onDidProjectsDelete', 'onDidServerModeChange']) if (typeof api?.[name] === 'function') subscriptions.push(api[name](() => invalidate()));
    }).then(undefined, () => undefined);
    return new vscode.Disposable(() => { disposed = true; subscriptions.forEach(s => s.dispose()); });
}
