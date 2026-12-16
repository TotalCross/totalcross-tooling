/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

import * as path from 'path';
import * as Mocha from 'mocha';
import {readdirSync} from 'fs';

export function run(): Promise<void> {
	const mocha = new Mocha({ui: 'tdd', color: true});
	for (const file of readdirSync(__dirname).filter(name => name.endsWith('.test.js'))) {
		mocha.addFile(path.join(__dirname, file));
	}
	return new Promise((resolve, reject) => {
		mocha.run(failures => failures ? reject(new Error(failures + ' tests failed.')) : resolve());
	});
}
