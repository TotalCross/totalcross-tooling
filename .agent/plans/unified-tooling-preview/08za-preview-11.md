<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Preserve typed characters in Live Preview


## Purpose / Big Picture


Type Porto or ação in field-notes and check that Edit receives the same
text once. Keep keyboard navigation, editor shortcuts and focus escape.


## Progress


- [x] 2026-12-30. Verify the 26 lab checksums, P10 checkpoint and patch applicability.
- [x] Reproduce the installed failure and prove the browser behavior.
- [x] Implement and test only the webview keyboard correction.
- [ ] Build the pinned VSIX, check both SDKs, prepare two desktop profiles and seal evidence.


## Context and Orientation


Work in $HOME/repos/totalcross-recovery-ab/preview11 on
codex/preview11 at base a7f287a96cbe03361564f19139fa0f4782c76451.
E is the sibling preview11-evidence. Read the order and README in
E/kit/TotalCross-Preview-11-Laboratorio. The webview is the embedded
browser in vscode-extension/src/preview-view.ts. The companion is the
Java CLI from preview10-evidence/distribution/assembly10.


## Plan of Work


Use the official SDK and the lab negative control, then a headless VS Code
Server and Chromium. Make separate English commits for input and its
regressions, distribution documentation and review. Never modify Java.


## Concrete Steps


Use git apply --check for keyboard.patch and tests.patch, then inspect
each change separately. Use npm run compile and npm run verify:vsix in
vscode-extension with TOTALCROSS_COMPANION_JAR and
TOTALCROSS_COMPANION_SHA256 pinned to the frozen P10 CLI. Run the suite
in the isolated server. Record artifact identity and replay commands in 08ZA.


## Validation and Acceptance


Require the same extension on Central SDK 7.3.0 and Packages 7.3.1
(52668610488, artifact 18207580816), correct Edit values and screenshots,
unchanged companion and 46 primaries. Cover H2 inherited failures, XML,
Package, rotation, density and a short comparison. Reserve physical input
and desktop review for December 31.


## Idempotence and Recovery


Use fresh directories and labels. Preserve P10 profiles and worktrees.
No publication, signing, credentials, remote changes or Phase D.


## Surprises & Discoveries


The lab SDK differed from the Central hash. The lab VSIX is a comparison
input only. Test real composition separately from simulated events.


## Decision Log


Keep version 0.1.0 pre-release, SDK minimum 7.3.0 and the existing wire
format. Defer hidden panel optimization and SDK work.


## Outcomes & Retrospective


The installed P10 returned PORTO and ORTO. The supplied patch fixed
case but Chromium ignored composition on the canvas. Use a textarea
and composition listeners to receive committed text. Eight focused tests
passed in 4bfa609. A development-only audit finding required the Mocha
override update in 72218f6. No runtime library changed. The nested
Packages ZIP and JAR matched the joint qualification. See E/logs/pins.json.


## Editorial Report


Complete at the manual review gate.

Initial revision documenting the approved work and reproduction plan.
