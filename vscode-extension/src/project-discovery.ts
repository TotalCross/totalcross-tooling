/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import {promises as fs} from 'fs';
import * as path from 'path';
import {BuildTool} from './project-layout';

export type ProjectBuildSystem = BuildTool | 'mixed';

export interface ProjectDiscovery {
    root: string;
    moduleRoot: string;
    workspaceFolder: string;
    buildTool: ProjectBuildSystem;
    descriptors: string[];
    wrappers: string[];
    localExecutables: string[];
    sdkPresent: boolean;
    sdkVersion?: string;
    totalcrossPlugin: boolean;
    artifactRoots: string[];
    previewAvailable: boolean;
    packagingAvailable: boolean;
    deploymentAvailable: boolean;
    executable?: string;
    resolution: 'explicit' | 'active-editor' | 'session' | 'workspace' | 'candidate';
    warning?: string;
}

export interface DiscoveryOptions {
    projectUri?: string;
    activeEditorUri?: string;
    sessionRoot?: string;
    workspaceFolders?: readonly string[];
    platform?: NodeJS.Platform;
    searchPath?: string;
    pickProject?: (items: ProjectDiscovery[]) => Promise<ProjectDiscovery | undefined>;
}

const GRADLE_FILES = ['build.gradle', 'build.gradle.kts', 'settings.gradle', 'settings.gradle.kts'];
const MAX_CANDIDATES = 32;

async function isFile(file: string): Promise<boolean> {
    try { return (await fs.stat(file)).isFile(); } catch (_) { return false; }
}

async function read(file: string): Promise<string> {
    try { return await fs.readFile(file, 'utf8'); } catch (_) { return ''; }
}

async function executable(file: string, platform: NodeJS.Platform): Promise<boolean> {
    if (!await isFile(file)) return false;
    return platform === 'win32' || fs.access(file, 1).then(() => true, () => false);
}

async function localTool(tool: string, platform: NodeJS.Platform, searchPath: string) {
    const suffixes = platform === 'win32' ? ['.cmd', '.bat', '.exe'] : [''];
    for (const dir of searchPath.split(path.delimiter).filter(dir => path.isAbsolute(dir))) {
        for (const suffix of suffixes) {
            const candidate = path.join(dir, tool + suffix);
            if (await executable(candidate, platform)) return candidate;
        }
    }
}

const asList = (entry: any): any[] => !entry ? [] : Array.isArray(entry) ? entry : [entry];
const value = (node: any): string => String(node?._text ?? '').trim();

/** Only an active plugin execution bound through package qualifies for mvn package. */
function mavenInfo(text: string) {
    let pom;
    try { pom = require('xml-js').xml2js(text, {compact: true}).project; } catch { /* Invalid XML is not build evidence. */ }
    const matches = (artifact: string) => (item: any) =>
        value(item.groupId) === 'com.totalcross' && value(item.artifactId) === artifact;
    const sdk = asList(pom?.dependencies?.dependency).find(matches('totalcross-sdk'));
    const plugin = asList(pom?.build?.plugins?.plugin).find(matches('totalcross-maven-plugin'));
    const bound = asList(plugin?.executions?.execution).some(e =>
        ['prepare-package', 'package'].includes(value(e.phase)) && asList(e.goals?.goal).some(g => value(g) === 'package'));
    return {sdk: !!sdk, version: value(sdk?.version), plugin: !!plugin, bound, output: value(pom?.build?.directory)};
}

function gradleInfo(text: string) {
    const code = text.replace(/\/\*[\s\S]*?\*\//g, '').replace(/(^|\s)\/\/[^\n]*/g, '$1');
    const sdk = /com\.totalcross:totalcross-sdk(?::([^'"\s]+))?/.exec(code);
    const plugin = /(?:\bid\s*\(?\s*|apply\s+plugin\s*:\s*)['"]com\.totalcross\.application['"][^}\n;]*/.exec(code);
    const applied = !!plugin && !/\bapply\s*(?:\(\s*)?false/.test(plugin[0]);
    const output = /\bbuildDir\s*=\s*(?:file\(\s*)?['"]([^'"]+)['"]/.exec(code)?.[1];
    return {sdk: !!sdk, version: sdk?.[1], plugin: applied, bound: applied, output};
}

const inside = (file: string, dir: string) => file === dir || file.startsWith(dir + path.sep);

async function describe(moduleRoot: string, workspaceFolder: string, options: DiscoveryOptions,
                        resolution: ProjectDiscovery['resolution']): Promise<ProjectDiscovery | undefined> {
    const platform = options.platform ?? process.platform;
    const descriptors: string[] = [];
    for (const name of [...GRADLE_FILES, 'pom.xml']) if (await isFile(path.join(moduleRoot, name))) descriptors.push(name);
    if (!descriptors.length) return;
    const maven = descriptors.includes('pom.xml');
    const buildTool = maven ? descriptors.length > 1 ? 'mixed' : 'maven' : 'gradle';
    const tool = maven ? 'mvn' : 'gradle';
    const script = tool + 'w' + (platform === 'win32' ? maven ? '.cmd' : '.bat' : '');
    const wrappers: string[] = [];
    let root = moduleRoot, warning: string | undefined, wrapper: string | undefined;
    for (let dir = moduleRoot; inside(dir, workspaceFolder); dir = path.dirname(dir)) {
        const launcher = path.join(dir, script);
        const properties = path.join(dir, maven ? '.mvn' : 'gradle', 'wrapper', maven ? 'maven-wrapper.properties' : 'gradle-wrapper.properties');
        if (await isFile(launcher)) {
            wrappers.push(launcher);
            if (!await executable(launcher, platform)) warning ??= script + ' is not executable.';
            else if (!await isFile(properties) || (!maven && !await isFile(path.join(dir, 'gradle/wrapper/gradle-wrapper.jar')))) {
                warning ??= script + ' is incomplete. Restore the project wrapper files.';
            } else { root = dir; wrapper = launcher; warning = undefined; break; }
        }
        if (maven ? await isFile(path.join(dir, 'pom.xml')) :
            await isFile(path.join(dir, 'settings.gradle')) || await isFile(path.join(dir, 'settings.gradle.kts'))) root = dir;
        if (dir === workspaceFolder || path.dirname(dir) === dir) break;
    }
    const local = await localTool(tool, platform, options.searchPath ?? process.env.PATH ?? '');
    const runner = wrapper || local;
    const info = maven ? mavenInfo(await read(path.join(moduleRoot, 'pom.xml'))) :
        gradleInfo(await read(path.join(moduleRoot, descriptors.find(name => name.startsWith('build.')) ?? 'build.gradle')));
    const custom = info.output?.replace(/^\$\{(?:project\.)?basedir\}\//, '');
    const output = custom && !custom.includes('$') ? path.resolve(moduleRoot, custom) : undefined;
    const bases = buildTool === 'mixed' ? ['build/totalcross', 'target'] :
        [maven ? 'target' : 'build/totalcross'];
    if (output && inside(output, moduleRoot)) bases.unshift(maven ? output : path.join(output, 'totalcross'));
    const artifactRoots = [...new Set(bases.flatMap(base =>
        ['linux_arm', 'linux_arm64'].map(arch => path.resolve(moduleRoot, base, 'install', arch))))];
    const vm = await Promise.all(artifactRoots.map(dir => isFile(path.join(dir, 'libtcvm.so'))));
    if (!info.plugin) warning = 'The TotalCross ' + (maven ? 'Maven' : 'Gradle') + ' packaging plugin was not detected. Check the build descriptor.';
    else if (!info.bound) warning = 'Bind the TotalCross Maven package goal to the package phase in pom.xml.';
    else if (!runner) warning ??= 'No usable wrapper or local ' + tool + ' installation was found. Check PATH.';
    if (buildTool === 'mixed') warning = 'Both Maven and Gradle descriptors are present. Run the intended build explicitly.';
    return {root, moduleRoot, workspaceFolder, buildTool, descriptors, wrappers, localExecutables: local ? [local] : [],
        sdkPresent: info.sdk, sdkVersion: info.version, totalcrossPlugin: info.plugin, artifactRoots,
        previewAvailable: info.sdk, packagingAvailable: buildTool !== 'mixed' && info.bound && !!runner,
        deploymentAvailable: vm.some(Boolean), executable: runner, resolution, warning};
}

/** Breadth first across all roots. Never descend into generated trees or follow directory links. */
export async function listProjectCandidates(workspaceRoots: readonly string[], options: DiscoveryOptions = {}) {
    const queue = workspaceRoots.map(folder => ({dir: path.resolve(folder), workspace: path.resolve(folder), depth: 0}));
    const found = new Map<string, ProjectDiscovery>();
    for (let count = 0; queue.length && count < MAX_CANDIDATES + workspaceRoots.length; count++) {
        const {dir, workspace, depth} = queue.shift()!;
        const project = await describe(dir, workspace, options, depth ? 'candidate' : 'workspace');
        if (project) found.set(dir, project);
        if (depth >= 3) continue;
        for (const child of await fs.readdir(dir, {withFileTypes: true}).catch(() => [])) {
            if (queue.length >= MAX_CANDIDATES + workspaceRoots.length) break;
            if (!child.isDirectory() || /^(?:\.|node_modules$|build$|target$|out$|src$)/.test(child.name)) continue;
            queue.push({dir: path.join(dir, child.name), workspace, depth: depth + 1});
        }
    }
    return [...found.values()];
}

export async function resolveProject(options: DiscoveryOptions): Promise<ProjectDiscovery | undefined> {
    const folders = options.workspaceFolders?.map(f => path.resolve(f)).sort((a,b) => b.length - a.length) ?? [];
    let search = folders;
    for (const [uri, resolution] of [[options.projectUri, 'explicit'], [options.activeEditorUri, 'active-editor'],
        [options.sessionRoot, 'session']] as const) {
        if (!uri) continue;
        const file = path.resolve(uri);
        const boundary = folders.find(folder => inside(file, folder));
        if (!boundary) { if (resolution === 'explicit') return; continue; }
        let cursor = await isFile(file) ? path.dirname(file) : file;
        while (inside(cursor, boundary)) {
            const project = await describe(cursor, boundary, options, resolution);
            if (project) return project;
            if (cursor === boundary) break;
            cursor = path.dirname(cursor);
        }
        search = [boundary];
        if (resolution === 'explicit') break;
    }
    const candidates = await listProjectCandidates(search, options);
    return candidates.length === 1 ? candidates[0] : candidates.length ? options.pickProject?.(candidates) : undefined;
}
