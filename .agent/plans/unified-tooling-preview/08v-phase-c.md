<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Implement and qualify the environment-owned preview

## Purpose / Big Picture

Deliver an installable VSIX for local testing first. The owner authorized
Phase C only. Open a Java project with the published SDK, select a component,
save and see the compiled result without an extra Tooling compiler.

## Progress

- [x] 2026-12-16 05:33 UTC Verify release 3f1886618a7d7c7104d20ea355522f1e67c60880
  and independent 08S, 08T and 08U evidence. Check the Central SDK digest.
- [x] C1 Test the packaged extension and companion in isolated VS Code.
- [ ] C2 Measure real presentation, failures, replacement and retention.
- [ ] C3 Qualify standalone adapters and isolated deployment.
- [ ] C4 Inspect staged consumers, distribution and remaining platform gaps.

## Context and Orientation

The private parent directory is $HOME/repos/totalcross-recovery-ab.
Use phase-c on release/0.1.0-beta.1-phase-c. Preserve sibling supervision
478b4654d931e0e84064d0ee74b1c3f8b7ae4e10, ide-preview-lab a41b539 and
pixel-performance-lab 6ef1e7a. Read their plans 08S through 08U, RESULTS.md
and DECISION.md for the approved approach. Keep 08R historical.
The full owner requirements are in the local attachment
26586c18-dfc6-4d1e-aa9a-e4716f40a0f7/Pasted text.txt under ~/.codex/attachments.

## Plan of Work

The supervisor owns V1 transport, VS Code presentation, integration and
acceptance. Luna owns the worker in c-runtime, IDE model and observation
in c-java and VSIX packaging in c-packaging. Review individual local commits
before integration. Subsequent slices cover standalone and release tooling.

## Decision Log

Use one persistent Java worker from the companion JAR, with the extension
as V1 host. The IDE owns compilation. Keep PNG compatibility, negotiate
larger bounded frames, and replace the worker for MainWindow transitions.
Never switch a user's importer. No SDK changes or Phase D actions.

## Concrete Steps

    cd $HOME/repos/totalcross-recovery-ab/phase-c
    source ../phase-c-evidence/env
    (cd tooling-java && ./gradlew --max-workers=2 test :tooling-cli:fatJar)
    (cd vscode-extension && npm run compile && npm run verify:vsix)

## Validation and Acceptance

Inspect the actual package and run it headlessly against plugin-free
Maven, Gradle and plain Java projects. Confirm updated pixels, error
retention, explicit builds, control input and shutdown. Validate external
builds, outputs, consumers and release metadata before the final gate.

## Idempotence and Recovery

Use named worktrees and new delivery filenames. Keep originals and
unpublished work untouched. Use only private profiles and dependency caches.

## Artifacts and Notes

Use ../phase-c-evidence/logs and ../deliveries. No tester feedback yet.

## Interfaces and Dependencies

SDK 7.3.0 digest c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6.
Java 17, V1 loopback, Red Hat Java API, canvas RGBA and native build adapters.

## Surprises & Discoveries

Gradle Build Server default requires explicit builds in the 08U controls.

## Outcomes & Retrospective

Baseline verified. Implementation and qualification are in progress.

## Editorial Report

Reconcile measured outcomes and unsupported claims before final approval.

Revision 1. Start the authorized implementation from the release baseline.

### 2026-12-16 05:51 UTC — C1 delivery

Source 731363161d112b61938acb69ef09eefd84a31d12. Run npm run verify:vsix
in vscode-extension after sourcing ../phase-c-evidence/env from the repo
root. Delivered ../deliveries/totalcross-vscode-0.1.0-preview.1.vsix
(ecde0c85c3ddd06e4c351dc6821c0928c0e12caab504e78cb601a90d35ae657e),
companion 535acda8cdfd73e4f2e7eb63401e3ea6be6a0e55c571076908e71f5c98e96450.
See adjacent instructions, examples-1 and checksum. Tester notified.

X is ../phase-c-evidence. From X use bash install.sh UNIQUE, bash run
UNIQUE mv RUN, then bash check RUN mv in a second shell. Touch RUN/stop
to finish. Use gr for Buildship. Personal-use local server license accepted
by owner. Keep tokens and unfiltered server logs private. See logs/smoke-mv4,
logs/smoke-gr4, {mv4,gr4}/pixels.jsonl and logs/shutdown4. Real installed
VSIX on VS Code Server 1.150.0, Java extension 1.59.0, JDK 17, SDK 7.3.0.
Red, blue, green and pointer purple verified at canvas center. A missing
symbol retained the preceding image. Repair, refresh and restart passed.
Two worker PIDs reduced to one on Stop and none after workspace shutdown.
Earlier runs mv1–mv3 caught SDK identity, null facade loop, stale repaint
and startup request 0 collisions. Repaint the live window on its event
thread before copying the screen. Timers and slow consumers still need work.

Ownership under the private parent: c-api for future SDK compatibility,
c-dist for CI and release build metadata, c-tests for package/test assets,
c-portal for task inputs, c-desktop for standalone and c-deploy for deploy.
The deploy agent mistakenly committed 5d484810c3fb5779ae578f5606d95ba4ba8bf587
and b737e28d5cb58ef74564ea34651c4287c8ef5076 on the intermediate experimental
clone middle based on 501bcbd35a3dd6119f81cda3051ab6f3456241ec. Neither
history nor the three benchmark labs were rewritten. Use the exact base for
historical comparisons. The recovered implementation is in c-deploy.
Review c-sdk731 results independently. Run C2 from X with ../py/bin/python
bench.py timing1 mv 240 24. Keep separate the server model, editor event,
compiler, output observation and canvas times.

### 2026-12-16 06:22 UTC — integration and regression checks

- [x] C2 Measure 205 source edits with a persistent worker, sample JFR,
  verify actual pointer-to-canvas timings, slow consumers and viewport changes.
- [x] C3 Verify Maven, Gradle, TCZ and negative deployment paths on this host.
- [x] C4 Stage candidates, check both markers and catalog, run Invoker and
  installed VSIX suites. Graphical and cross-platform gates remain open.

Preview 2 came from 014ec54b74c85bed8b8a448b59dd2853e1c4ec49, SHA-256
22258e323aa1cf420286b5e4ab4e1a84af6e4d387675713c142951c884d5b42c.
Preview 3 came from f022e6587c03f996012128f9ea51e7203cf46a41, SHA-256
1017c3365c2f7e6661f6d4658433625b5123a00d62ab23d8d7a0c47639b8ab90.
Both carry companion dedd8671ba437967c436745857b0d4a7af1e3f3e6af6c0f37dc3cb2b47392a83.
Use the preview.1 filename pattern with 2 or 3. Both deliveries announced.
No product feedback received. X/mv8 holds long-run data. Use X/final9
pointer events instead of the clicks timed before dismissing browser UI.
A switch during Java discovery was lost in final9 and passed in mv10.
The external multi-project fixture found an absent runtime JAR, corrected
in 36130ce. A rebuilt JAR additionally needs a new session loader. Verify
with X/logs/more-h, jar12, mv12 and gr12. Supersede the local 08R manifest
only after checking the companion against stage-h. Leave 08R evidence intact.
