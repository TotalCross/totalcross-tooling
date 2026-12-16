/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import * as vscode from 'vscode';
import {createHash} from 'crypto';
import {linuxPackage, LinuxPackage, possiblyOutdated, transfer} from './linux-package';
import {commandProject, packageModule} from './packager';

const {NodeSSH} = require('node-ssh');

async function choosePackage(uri?: vscode.Uri, sessionRoot?: string): Promise<LinuxPackage | undefined> {
    const direct = uri && await linuxPackage(uri.fsPath);
    if (direct) return direct;
    const {project, cancelled} = await commandProject('deploy', uri, sessionRoot);
    if (cancelled) return;
    if (project) {
        const packages = (await Promise.all(project.artifactRoots.map(linuxPackage))).filter((p): p is LinuxPackage => !!p);
        const selected = packages.length > 1 ? (await vscode.window.showQuickPick(
            packages.map(pkg => ({label: pkg.name + ' (' + pkg.arch + ')', description: pkg.dir, pkg})),
            {title: 'Choose a Linux ARM package'}))?.pkg : packages[0];
        if (packages.length && !selected) return;
        if (selected && !await possiblyOutdated(selected, project.moduleRoot, project.descriptors)) return selected;
        const action = await vscode.window.showWarningMessage(selected ?
            'The Linux ARM package may be out of date.' : 'No complete Linux ARM package found in ' + project.moduleRoot + '.',
            ...selected ? ['Use Existing Package'] : [], 'Choose Package Folder', 'Package');
        if (action === 'Use Existing Package') return selected;
        if (action === 'Package') await packageModule(project);
        if (action !== 'Choose Package Folder') return;
    }
    const folder = await vscode.window.showOpenDialog({title: 'Select a packaged Linux ARM folder',
        canSelectFiles: false, canSelectFolders: true, canSelectMany: false});
    if (!folder?.length) return;
    const pkg = await linuxPackage(folder[0].fsPath);
    if (!pkg) void vscode.window.showErrorMessage('Select a Linux ARM output folder with one application, its TCZ and matching libtcvm.so.');
    return pkg;
}

export async function deploy(uri?: vscode.Uri, sessionRoot?: string, run = false): Promise<boolean> {
    if (!vscode.workspace.isTrusted) return false;
    const pkg = await choosePackage(uri, sessionRoot);
    if (!pkg) return false;
    const mode = run ? 'Transfer and Launch' : await vscode.window.showQuickPick(['Transfer Only', 'Transfer and Launch'],
        {title: 'Deploy ' + pkg.name + ' to Linux ' + pkg.arch + ' over SSH'});
    if (!mode) return false;
    const username = await vscode.window.showInputBox({prompt: 'SSH username'});
    if (!username) return false;
    const host = await vscode.window.showInputBox({prompt: 'Linux ' + pkg.arch + ' device hostname or IP address'});
    if (!host) return false;
    const remote = await vscode.window.showInputBox({prompt: 'Absolute application directory on the device',
        value: '/home/' + username + '/' + pkg.name,
        validateInput: text => !/^\/[^\r\n\0]+$/.test(text) || text.split('/').includes('..') ? 'Enter an absolute application path.' : undefined});
    if (!remote) return false;
    if (!await vscode.window.showWarningMessage(mode + ' on ' + username + '@' + host + '?',
        {modal: true, detail: pkg.dir + '\nCopy the launcher, TCZ files and shared libraries to ' + remote +
            '. Files with matching names will be overwritten.'}, mode)) return false;
    const password = await vscode.window.showInputBox({prompt: 'SSH password', password: true});
    if (password === undefined) return false;
    const ssh = new NodeSSH();
    try {
        await ssh.connect({username, host, password, port: 22, tryKeyboard: true,
            hostVerifier(key: Buffer, verify: (ok: boolean) => void) {
                const digest = createHash('sha256').update(key).digest('base64').replace(/=+$/, '');
                void vscode.window.showWarningMessage('Verify the SSH host key for ' + host,
                    {modal: true, detail: 'Compare this fingerprint with the device before connecting.\nSHA256:' + digest},
                    'Trust Once').then(choice => verify(choice === 'Trust Once'), () => verify(false));
            },
            onKeyboardInteractive(_name: string, _instructions: string, _language: string,
                                  prompts: {prompt: string}[], finish: (answers: string[]) => void) {
                finish(prompts.length === 1 && /password/i.test(prompts[0].prompt) ? [password] : []);
            }});
        if (!await transfer(ssh, pkg, remote, mode === 'Transfer and Launch')) {
            void vscode.window.showErrorMessage('Transfer completed, but the remote application exited unsuccessfully.');
            return false;
        }
        void vscode.window.showInformationMessage(mode + ' completed for ' + pkg.name + '.');
        return true;
    } catch {
        void vscode.window.showErrorMessage('SSH deployment failed. Check the device, credentials and destination permissions.');
        return false;
    } finally { ssh.dispose(); }
}

export async function deployAndRun(uri?: vscode.Uri, sessionRoot?: string): Promise<void> {
    await deploy(uri, sessionRoot, true);
}
