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
- [x] Clean the universal extension and verify its behavior and timings.
- [x] Verify the exact assembly, examples, desktop profiles and local archive.
- [x] 2026-12-29 00:45 BRT. Verify closed VSIX, official gate, the
  isolated FINAL=1 exercise, XML interactions and all native controls.
- [x] Finish sequential performance comparisons and seal the evidence.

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

### Editorial Summary

Preview 10 shows a real initialization error when a component inherits
its failing method. The message names the defining source file. Fixing
the failing condition restores the postcard automatically.

### Original Plan versus Actual Outcome

The plan called for one corrected CLI across the distribution and VSIX.
The isolated distribution agent ran the existing central scripts locally.
The maintainer received the handoff for agent 2. Reproduction by that
separate session is still unconfirmed.

### What Changed

Java a3ae1f4 scopes failure attribution by loaded hierarchy and loader.
Extension 3b50757 pins the CLI and cleans the universal staging tree.
08R 458ec8d identifies the pre-release files.

### Decisions and Trade-offs

Keep SDK 7.3.0 and replace the worker on resize. State preservation via
the newer SDK stays outside this iteration. Retain the current host,
protocol and compilation path.

### Unexpected Problems and Discoveries

A resized XML test started in the wrong profile. Starting the worker at
the requested size restored expected geometry. The prior long selection
spikes did not recur. Three smaller outliers warrant monitoring.

### Validation and Measurable Results

Run bash h2 review-h2 "$V" from E with the VSIX path in V. Protocol
results moved from 3/6 to 6/6 and host results from 1/2 to 2/2.
Ten consumers, 32 package rows and five ARM64 runs passed. All 400 P10
measured selections landed below 80 ms in the headless comparison.
The hidden worker still generated frames.

### Useful Evidence and Examples

See .agent/evidence/unified-tooling-preview-08z.md, E/paired.json,
E/metrics.json and E/inherited10. In field-notes, set FAIL_ON_START
in InheritedPoster.java to true and save to see FailBase.java:24.

### Limitations, Remaining Work, and Open Questions

Native human checks, issuer disposition and later 7.3.1 requalification
remain pending. Investigate uppercase typing and hidden CPU separately.
The manifest is a candidate until reviewed.

### Possible Article Angles

Explain how an inherited callback escaped attribution and why the same
class name can represent two revisions in a running application.

### Suggested Narrative

Start with the missing stamp. Follow the SDK trace back to the base
class, then demonstrate the error and repair on the closed package.

### Claims Requiring Human Review

Confirm desktop behavior and review the frozen candidate. Do not infer
physical frame rates, device readiness or publication approval from this
local rehearsal.

Revision of December 29, 2026. Record the technical evaluation and stop
before manual acceptance. See E/RESUME.md for the verified archive digest.
