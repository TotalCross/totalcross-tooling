<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Qualify inherited failures and a single Preview 10 distribution

## Purpose / Big Picture

A developer opening a component with a broken inherited initializer must
see its true source and recover on save. Ship one identical local CLI inside
the preview and the distribution. Stop for human review.

## Progress

- [x] 2026-12-29. Verify all 44 kit checksums and reproduce Preview 9.
- [x] Fix Java and run unit, protocol and host regressions. Hand off the SHA.
- [ ] Clean the universal extension and verify its behavior and timings.
- [ ] Verify the exact assembly, examples, desktop profiles and local archive.

- [x] 2026-12-29 00:45 BRT. Verify closed VSIX, official gate, the
  isolated FINAL=1 exercise, XML interactions and all native controls.
- [ ] Finish sequential performance comparisons and seal the evidence.

## Context and Orientation

Start at b34f566b1e56621522b36e7038a324372b1c6570 in codex/preview10.
E is $HOME/repos/totalcross-recovery-ab/preview10-evidence.
See E/kit/Preview-10/ORDEM-AGENTE-1.md, the 08Y report and E/negative.
The worker is the child JVM rendering a class selected in VS Code.

## Plan of Work

Make separate worker, extension packaging and evaluation commits. Follow
repository license checks, staged review and conventional messages.
Keep 3.0.0-beta.1, pre-release 0.1.0, SDK 7.3.0 and frozen KnowCodeXML
2.0.0. Use separate workspaces, caches and new output paths.

## Concrete Steps

From E run bash java :preview-worker:test :tooling-cli:fatJar and
bash h2 LABEL ABSOLUTE_VSIX with a new label. Recheck the final archive
using the supplied alignment checker and distribution gate. Retain raw logs.

## Validation and Acceptance

Expect six protocol passes, two host passes, recovery without partial
frames, identical JAR bytes, real XML, loopback SSH/SFTP and local packaging.
Separate human review from headless tests.

## Idempotence and Recovery

Preserve all previous candidates. Do not sign, upload, change remotes or
start Phase D. Return to the previous isolated profile to roll back.

## Surprises & Discoveries

Both Preview 9 tests exit 1. Only inherited cases lose the 1,045 stamp pixels.

The unchecked Windows Pageant helper was present alongside node-gyp
artifacts. Deployment uses password and keyboard authentication. The
universal archive now excludes those native files and keeps the licenses.

## Decision Log

Keep worker replacement on resize. Revisit same-session SCREEN_CHANGE after
SDK 7.3.1 qualification (partial RC1 323bba14b, issue #607 fix 1cfcdcc5d).
The scaled Graphics.getPixel work and RC2 remain independent.

## Outcomes & Retrospective

The handoff used Java a3ae1f4b8137137f5d86bf5e2970b0a7ff0f7414.
Extension packaging is 3b507570b9423180de482e6e34ed542722826dea. The
08R checkpoint is 458ec8d. The local distribution agent used the existing
central scripts in E/distribution. E/AGENT-2.md records the separate review
request. The external session has not confirmed its own reproduction.

Use E/private/candidate10.json for this rehearsal only. Both protocol and
host checks passed on the final VSIX. The preliminary 46-file manifest
matched all four frozen library files. The isolated VM was stopped. No
desktop window was opened. Never include private inputs in review archives.

## Editorial Report

Complete after the final verified milestone.

Initial revision recording the negative controls and authorized scope.
