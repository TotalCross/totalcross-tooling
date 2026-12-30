/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

import * as assert from 'assert';
import {isQualifiedPreviewSdk} from '../../ide-model';

suite('Preview SDK identity', () => {
    test('accepts the Central baseline and the qualified Packages build', () => {
        assert.ok(isQualifiedPreviewSdk('c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6'));
        assert.ok(isQualifiedPreviewSdk('ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241'));
    });

    test('rejects a lab copy, a one-digit mismatch and version labels', () => {
        assert.ok(!isQualifiedPreviewSdk('ee406a851ae6fba5670d289ee82b889133315335851a7e107943939480d286f8'));
        assert.ok(!isQualifiedPreviewSdk('ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8240'));
        assert.ok(!isQualifiedPreviewSdk('7.3.1'));
    });
});
