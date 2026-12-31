/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

'use strict';

const crypto = require('crypto');
const {execFileSync} = require('child_process');

const archive = process.argv[2];
if (!archive) {
    throw new Error('Usage: node tools/verify-vsix.js <extension.vsix>');
}

const names = execFileSync('unzip', ['-Z1', archive], {encoding: 'utf8'}).trim().split('\n');
const entries = new Set(names);
if (entries.size !== names.length) {
    throw new Error('Duplicate VSIX entry.');
}
const required = [
    'extension.vsixmanifest',
    'extension/package.json',
    'extension/out/extension.js',
    'extension/out/PreviewSdkProbe.class',
    'extension/companion/totalcross-tooling.jar',
    'extension/companion/totalcross-tooling.sha256',
    'extension/LICENSE.txt',
    'extension/NOTICE',
    'extension/AUTHORS.md',
    'extension/node_modules/env-paths/package.json',
    'extension/node_modules/fs-extra/package.json',
    'extension/node_modules/jsonfile/package.json',
    'extension/node_modules/node-ssh/package.json',
    'extension/node_modules/xml-js/package.json',
    'extension/node_modules/ssh2/lib/protocol/constants.js',
    'extension/node_modules/ssh2/LICENSE',
    'extension/node_modules/node-ssh/LICENSE.md',
    'extension/node_modules/asn1/LICENSE',
    'extension/node_modules/bcrypt-pbkdf/LICENSE'
];
const forbidden = [
    /\/(?:cpu-features|ssh2\/lib\/protocol\/crypto)\/build\//,
    /\.(?:node|o|a|dll|dylib|so|exe|lib|obj)$/i,
    /\/(?:googletest\.CMakeLists\.txt\.in|ndk-compat-test\.c|test_integration\.sh|safer-buffer\/tests\.js|xml-js\/(?:bin\/test\.(?:xml|json)|types\/xml-js-tests\.ts))$/,
    /^extension\/(?:src|tests|\.vscode|\.vscode-test|\.github|\.agent)\//,
    /^extension\/out\/test\//,
    /^extension\/out\/.*\.map$/,
    /^extension\/node_modules\/(?:@[^/]+\/)?[^/]+\/(?:examples|test|tests|__tests__|fixtures|\.github)\//,
    /(?:^|\/)child_process\/package\.json$/,
    /(?:^|\/)(?:id_rsa|id_ed25519|private[-_]?key|credentials?)(?:\.|$)/i,
    /\.(?:pem|p12|pfx|key)$/i
];
const creator = execFileSync('unzip', ['-p', archive, 'extension/out/creator.js'], {encoding: 'utf8'});
if (/[a-f0-9]{24}/i.test(creator) || /DEFAULT_ACTIVATION_KEY/.test(creator)) {
    throw new Error('The project creator must not embed a registration key.');
}
const missing = required.filter((entry) => !entries.has(entry));
const unexpected = Array.from(entries).filter((entry) => forbidden.some((pattern) => pattern.test(entry)));
if (missing.length || unexpected.length) {
    throw new Error(`Invalid VSIX contents: missing=${missing.join(',') || 'none'} unexpected=${unexpected.join(',') || 'none'}`);
}
// Stable archives must omit the Marketplace flag, even with Value="false".
const text = entry => execFileSync('unzip', ['-p', archive, entry], {encoding: 'utf8'});
const pkg = JSON.parse(text('extension/package.json'));
const manifest = require('xml-js').xml2js(text('extension.vsixmanifest'), {compact: true});
const metadata = manifest.PackageManifest.Metadata;
const identity = metadata.Identity._attributes;
const expectedPackage = require('../package.json');
for (const [field, attribute] of [['publisher', 'Publisher'], ['name', 'Id'], ['version', 'Version']]) {
    if (pkg[field] !== expectedPackage[field] || identity[attribute] !== pkg[field]) {
        throw new Error('Inconsistent VSIX identity: ' + field);
    }
}
const properties = [].concat(metadata.Properties.Property || []);
if (pkg.preview || pkg.__metadata?.isPreReleaseVersion ||
    properties.some(property => property._attributes?.Id?.toLowerCase() === 'microsoft.visualstudio.code.prerelease')) {
    throw new Error('A stable VSIX must not contain pre-release metadata.');
}
const read = name => execFileSync('unzip', ['-p', archive, 'extension/companion/' + name],
    {maxBuffer: 64 * 1024 * 1024});
const digest = crypto.createHash('sha256').update(read('totalcross-tooling.jar')).digest('hex');
const expected = process.env.TOTALCROSS_COMPANION_SHA256;
if (read('totalcross-tooling.sha256').toString().trim() !== `${digest}  totalcross-tooling.jar`
    || (expected !== undefined && digest !== expected)) {
    throw new Error('VSIX companion checksum mismatch.');
}
console.log(`VSIX verified: ${required.length} required runtime/license entries; no source maps, test fixtures, or private-key files.`);
