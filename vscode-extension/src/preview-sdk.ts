/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */
import {execFile} from 'child_process';
import {promises as fs} from 'fs';
import * as path from 'path';

export interface PreviewSdk {
    file: string;
    version: string;
    stamp: string;
}

export function runtimePaths(model: {outputs: string[]; classpath: string[]; modulepath: string[]}): string[] {
    return [...new Set([...model.outputs, ...model.classpath, ...model.modulepath])];
}

async function stamp(file: string): Promise<string> {
    const s = await fs.stat(file);
    return [s.dev, s.ino, s.size, s.mtimeMs, s.ctimeMs].join('/');
}

export async function sdkChanged(sdk: PreviewSdk): Promise<boolean> {
    return sdk.stamp !== await stamp(sdk.file).catch(() => '');
}

/** Java imports may expose explicit Maven coordinates. Cache paths are not coordinates. */
export function checkProjectIdentity(sdk: PreviewSdk, entries: Record<string, unknown>[], root: string): void {
    for (const entry of entries) {
        if (typeof entry.path !== 'string' || path.resolve(root, entry.path) !== sdk.file) continue;
        const attrs = entry.attributes as Record<string, unknown> | undefined;
        const group = attrs?.['maven.groupId'], artifact = attrs?.['maven.artifactId'], version = attrs?.['maven.version'];
        if ((group && group !== 'com.totalcross') || (artifact && artifact !== 'totalcross-sdk') ||
            (version && version !== sdk.version)) {
            throw Error('Java dependency metadata disagrees with TotalCross SDK ' + sdk.version +
                '. Restore the matching dependency and reload the Java project.');
        }
    }
}

/** Run only during model discovery, never on a frame or key event. */
export async function inspectPreviewSdk(java: string, entries: string[]): Promise<PreviewSdk> {
    if (entries.some(entry => !entry || entry.includes(path.delimiter) || /[\0\r\n]/.test(entry))) {
        throw Error('Invalid runtime path. Remove line breaks and classpath separators from dependency paths.');
    }
    const output = await new Promise<string>((resolve, reject) => {
        const probe = execFile(java, ['-Djava.awt.headless=true', '-Dapple.awt.UIElement=true',
            '-Dfile.encoding=UTF-8', '-Xmx128m', '-cp', __dirname, 'PreviewSdkProbe'],
            {encoding: 'utf8', timeout: 15000, windowsHide: true, maxBuffer: 65536}, (error, stdout, stderr) => {
                if (!error) return resolve(stdout);
                const detail = stderr.split(/\r?\n/).find(line => line.startsWith('Live Preview SDK check failed:'));
                reject(Error(detail || 'Cannot inspect the TotalCross SDK. Select JDK 17 or newer and check the runtime JARs.'));
            });
        // Avoid command line limits, quoting and argument expansion for project paths.
        probe.stdin?.on('error', reject).end(entries.join('\0'));
    });
    const [version, file] = output.split('\n');
    if (!version || !file || !entries.includes(file)) throw Error('Invalid SDK inspection result. Check the project JDK.');
    return {version, file, stamp: await stamp(file)};
}
