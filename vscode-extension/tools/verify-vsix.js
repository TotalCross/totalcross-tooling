/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

'use strict';

const {execFileSync} = require('child_process');

const archive = process.argv[2];
if (!archive) {
    throw new Error('Usage: node tools/verify-vsix.js <extension.vsix>');
}

const entries = new Set(execFileSync('unzip', ['-Z1', archive], {encoding: 'utf8'}).trim().split('\n'));
const required = [
    'extension/package.json',
    'extension/out/extension.js',
    'extension/companion/totalcross-tooling.jar',
    'extension/companion/totalcross-tooling.sha256',
    'extension/LICENSE.txt',
    'extension/NOTICE',
    'extension/AUTHORS.md',
    'extension/node_modules/env-paths/package.json',
    'extension/node_modules/fs-extra/package.json',
    'extension/node_modules/jsonfile/package.json',
    'extension/node_modules/node-ssh/package.json',
    'extension/node_modules/xml-js/package.json'
];
const forbidden = [
    /^extension\/(?:src|tests|\.vscode|\.vscode-test|\.github|\.agent)\//,
    /^extension\/out\/test\//,
    /(?:^|\/)(?:id_rsa|id_ed25519|private[-_]?key|credentials?)(?:\.|$)/i,
    /\.(?:pem|p12|pfx|key)$/i
];
const missing = required.filter((entry) => !entries.has(entry));
const unexpected = Array.from(entries).filter((entry) => forbidden.some((pattern) => pattern.test(entry)));
if (missing.length || unexpected.length) {
    throw new Error(`Invalid VSIX contents: missing=${missing.join(',') || 'none'} unexpected=${unexpected.join(',') || 'none'}`);
}
console.log(`VSIX verified: ${required.length} required runtime/license entries; no source, tests, or private keys.`);
