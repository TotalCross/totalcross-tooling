<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Prevent false success and restore reliable input in Preview 9

## Purpose / Big Picture

After saving a broken component, a developer must see the cause and a
noninteractive last good picture. Repair must restore the live component.
Changing orientation must preserve selection. Density should increase the
number of rendered pixels while preserving layout and click targets.

## Progress

- [x] 2026-12-28 22:58 BRT. Verify clean candidate 31f6f9bc3f95d0fde28131c025be7617703b22a5,
  manual evidence and SDK. Create independent worktrees.
- [x] Reproduce and fix H2, I1, I2, G and H1 with focused tests.
- [x] Check group ownership, compact controls and explicit Refresh feedback.
- [ ] Build in private caches. Exercise both editors, compare visible output
  and timings, validate package consumers and prepare a private archive.
- [ ] Stop before manual approval and publication.

- [x] 2026-12-28 23:14 BRT. Build Java 23cce16351eb2e1ad057302d5c7083c04c3fdc7f,
  VSIX ee17381cac7fbaf137b730603f572e2ce139d36f. Verify both CLI installs.
  VS Code Server field9 passed 50 tests. Pending consumer and timing evidence.

## Context and Orientation

Work under $HOME/repos/totalcross-recovery-ab. The preview9
worktree on codex/preview9 owns integration. Siblings p9-worker, p9-input
and p9-matrix isolate Java, input and build work. Read manual-preview-8-evidence
RESUME.md, journal.json, Preview-8-acceptance.md, issues and runs.
Keep manual-preview-8 and phase-c2 read-only. The previous VSIX hash is
5fd1af311cd9f5025281142f3b61bdc303107320279dbcbfeb400c43b503ad13.
The companion is a JAR containing the Java process that renders application
classes. VS Code sends requests and draws returned pixels in a webview.

## Plan of Work

Trace Java readiness and exception handling, then use existing per-request
errors. In vscode-extension/src route actions through an allowlist, test
rejected requests and stale revisions, and transform input to logical units.
Commit experience changes separately. Review focused diffs, run license and
message validators and git diff --cached --check before every local commit.

## Concrete Steps

From preview9 run git status -sb. In vscode-extension use npm ci and npm
run compile. For local tests and delivery see ../preview9-evidence and the
08y evidence report. Use private JDK 17 and the Maven Central SDK 7.3.0
with SHA-256 c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6.
Use new isolated profiles. Never launch a visible editor during automation.

## Validation and Acceptance

Compare actual Poster pixels immediately and after settling, check error,
repair, both transports, keyboard and pointer actions, Problems and Refresh.
Compare repeated selection and save to frame samples sequentially. Verify
new JARs, both build tools, library containment and clean worker shutdown.
Identify separate desktop, browser, isolated and pending human checks.

## Idempotence and Recovery

Use fresh directories for each same-version candidate and profile. Keep
the previous kit for rollback. Never upload, rewrite, move remote refs,
use AWS or run a remote deployment. Leave Phase D suspended.

## Artifacts and Notes

Private request and logs live in ../preview9-evidence. Record final hashes
in the delivery manifest. Never distribute profiles, logs with tokens or caches.

## Interfaces and Dependencies

Keep the webview, loopback worker and SDK 7.3.0 contracts. Preserve the
3.0.0-beta.1 Java and plugin versions and the 0.1.0 pre-release VSIX.

## Surprises & Discoveries

The SDK can report a thrown exception and still produce a frame. A request
identifier alone cannot establish that the chosen component is visible.

Preview 8 rendered the incomplete Poster as current in field8. In field9 the
failed save retained the original pixel checksum with a blocking error and
repair restored input. The workbench default for autoLockGroups replaced
other editors' defaults in lock1. Guard1 preserved the full original map.

## Decision Log

Keep separate worker and webview checks. Never infer an error from arbitrary
application log text. Keep the editor group and workspace trust boundaries.

Use a single lock attempt on first activation of a new dedicated group.
Let the workbench restore its own state so explicit unlocks are respected.
The SDK posts 200 or 201 for pointer input. Track movement for release
coordinates without fabricating repeated press events. Consult the SDK
thread for Container.started before presenting a fresh selection.

## Outcomes & Retrospective

Pending local verification. Manual approval remains with the maintainer.

## Editorial Report

Pending the final comparison and recorded limitations.

Initial revision after the maintainer approved Preview 9.
