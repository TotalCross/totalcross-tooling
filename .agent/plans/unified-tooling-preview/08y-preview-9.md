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
- [x] Build in private caches. Exercise both editors, compare visible output
  and timings, validate package consumers and prepare a private archive.
- [x] Stop before manual approval and publication.

- [x] 2026-12-28 23:14 BRT. Build Java 23cce16351eb2e1ad057302d5c7083c04c3fdc7f,
  VSIX ee17381cac7fbaf137b730603f572e2ce139d36f. Verify both CLI installs.
  VS Code Server field9 passed 50 tests. Started consumer and timing checks.

- [x] 2026-12-28 23:30 BRT. Verified packaged examples, the offline library
  matrix, paired measurements and the 08R manifest at bedefa6.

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

The five regressions and three interface changes are ready for local
review. Use the six checks in the kit guide on one channel at a time.
Keep the same build hashes for any later SDK comparison. The new group
lock deliberately leaves ambiguous restoration to the workbench.
For the baseline, exact revisions, timings, limitations and lab commands
see .agent/evidence/unified-tooling-preview-08y.md.

## Editorial Report

### Editorial Summary

A broken postcard made the stamp vanish while the editor still suggested
success. Developers now get location, cause and a visibly stale postcard
until saving a repair. This is a private candidate awaiting desktop review.

### Original Plan versus Actual Outcome

All five failure cases have regression evidence and the editor keeps a
compact toolbar and Refresh acknowledgement. Automatic locking applies to
a new dedicated group at first activation. Restoring an existing group is
left to VS Code to respect the user's preferences.

### What Changed

Java commit 23cce16 gated rendering on SDK readiness and failure reporting.
Editor commits 7aba75f and e750b40 handled action routing and stale results.
Changes 0a3dbdd, b6e737e and 5b03d86 addressed usability. Revision ee17381
aligned screen and pointer coordinates and corrected Backspace.

### Decisions and Trade-offs

Keep the existing worker, editor and transport. Readiness needs a bounded
condition check. The SDK's typed error path requires a worker-only stream
wrapper. Revalidate both internal contracts on the next SDK.

### Unexpected Problems and Discoveries

The SDK can deliver a picture of App before the requested component starts.
A 300 ms control helped identify the race. CSS sizing alone still left Notes
outside the logical input area. A global lock default affected other editors.

### Validation and Measurable Results

Both installed payloads passed four immediate and four delayed selections
each. Six workbench rotations retained the expected pixels. All 50 editor
tests passed. Save medians stayed within 6 ms between corresponding runs.
The first Maven p95 was 1707 ms on Preview 9. It fell to 758 ms on repeat.

### Useful Evidence and Examples

See E/kit/evidence/functional/field8/failure.png beside field9/failure.png,
where E is $HOME/repos/totalcross-recovery-ab/preview9-evidence.
Use the adjacent baseline directory for the original input and frame logs.
The package directory records byte comparisons for both ARM architectures.

### Limitations, Remaining Work, and Open Questions

Desktop focus, keyboard layout, zoom and restored lock state await Fabio.
The workbench automation used a browser. XML execution and long-session
memory retention remain open. Publication requires separate authorization.

### Possible Article Angles

Show how an apparently successful frame can hide a failed
initialization step. Explain coordinate conversion with a bottom tab at 1.5×.

### Suggested Narrative

Start with the disappearing stamp. Reproduce it with the old VSIX, compare
the first valid frame to the settled frame, then demonstrate automatic repair.

### Claims Requiring Human Review

Do not claim desktop acceptance, speed parity, a leak-free runtime, a fix
to SDK issue #607 or compatibility with a future SDK.

Revision on 2026-12-28 after paired tests and isolated packaging. Supersedes
the initial plan status to record delivery scope and the manual review gate.
