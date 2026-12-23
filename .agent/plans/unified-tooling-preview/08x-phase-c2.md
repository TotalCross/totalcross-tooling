<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Restore library packaging and qualify preview 8

## Purpose / Big Picture

A developer who sets totalcrossLib should receive one application library
archive (TCZ) at the root of the Java JAR, without a name workaround.
An application using the library must carry the same bytes to its target.
Follow .agent/PLANS.md. Maintain this plan and review each local commit.

## Progress

- [x] 2026-12-23 15:34 BRT. Preserve the approved C.1 review and reproduce the missing TCZ.
- [x] Align six Java modules, Maven, Gradle and its two markers at 3.0.0-beta.1.
- [x] Validate both producers, four consumer pairs and incremental removal.
- [x] Check installed resize across all three screen types and Linux ARM64 headless execution.
- [x] Verify migration and task routing.
- [x] Check SDK issue 607, the installed extension, delivery hashes and report.

## Context and Orientation

Work in $HOME/repos/totalcross-recovery-ab/phase-c2 on
release/3.0.0-beta.1-phase-c2. Z means ../phase-c2-evidence. Its request.md
is the maintainer's December 23 review. Preserve ../phase-c at
21e34201e09f3bfbe757a7f110e9dbaed025f6cf, manifest dddfc35 and executable
94160423955232efea7b5ec4e3946ff3865bda3a. The maintainer deferred personal
evaluation until preview 8. The independent C.1 review is complete.

## Plan of Work

First reproduce Maven's incorrect attachment with clean KnowCodeXML classes.
Luna owns Maven TotalCrossMojo and TCZUtils, Gradle TotalCrossPackageTask
and editor resize probes in separate c2-maven, c2-gradle and c2-resize trees.
The supervisor owns version alignment, review, cross-build tests, packaging,
performance and delivery. Coordinate tooling-java/gradle.properties,
gradle-plugin/build.gradle, maven-plugin/pom.xml and VSIX generator defaults.
Verify plugin origin from fresh consumers. Test 320x240, 400x300, 480x360,
then 320x240 with center, bounds and pointer checks. End with evidence,
the editorial report and a manual approval gate.

## Concrete Steps

From the worktree export Z as the absolute evidence path and run

    source "$Z/env"
    cd "$Z"
    python3 compare.py 2.0.4-beta.1 before-new base-m2 "$Y/stage-c2"

Expect a failing archive assertion despite Maven success. Use a new directory
for each run. Compare with the released 2.0.4 and this candidate.

## Validation and Acceptance

Compare generated, embedded, extracted and installed TCZ bytes. Require failure
on missing output. Keep ordinary Java dependencies legal. Check Red Hat
Standard, correct new pixels after an edit, retention on error and repair.
Distinguish packaging, transfer and real execution in every report.

## Interfaces and Dependencies

Use Maven Central SDK 7.3.0 with matching distribution. Applications declare
it directly. KnowCodeXML keeps its independent coordinate and provided SDK.
No template injection. Keep the show(String) capability fallback for 7.3.0.
Issue 608 targets 7.4.0. Red Hat remains supported and Oracle experimental.

## Idempotence and Recovery

Keep caches, logs and fixtures private. Use only disposable test projects.
Keep previous deliveries. No external publication, device access, SDK edits,
remote refs or historical cleanup. Preserve the ten binaries for later
7.3.1 qualification and a future 12-component Central bundle with the
separately approved SDK and KnowCodeXML. Keep VSIX and SDK distribution separate.

## Surprises & Discoveries

Before the fix the deployer produced KnowCodeXMLLib.tcz but attachment
attempted null.tcz and swallowed ZipException. See Z/before/implicit/goal.log.

## Decision Log

The maintainer approved 3.0.0-beta.1 for tooling and prerelease 0.1.0 for
VS Code, reserving 0.2.0 for stable. A plugin-only patch requires compatibility
tests and aligned markers. No assumptions of Java 8 Maven host compatibility.

## Outcomes & Retrospective

The local review build is ready. See .agent/evidence/unified-tooling-preview-08x.md
for exact source references, fixture hashes, measurements and repeat commands.
The maintainer should use the VSIX with digest beginning 5fd1af311cd9.
Do not resume publication from this checkpoint.

## Editorial Report

### Editorial Summary

A library could build successfully without its native payload. Preview 8
checks that payload from the producer to the final application archive.

### Original Plan versus Actual Outcome

The independent review requested Maven attachment repair and coordinated
versioning. Repeat tests also exposed nested TCZs, Gradle sibling build
ordering, an Android process permission issue and unreadable error colors.

### What Changed

TotalCrossMojo and TCZUtils share the normalized library name. The Gradle
package task preserves the library on repeat. JdkCatalogInstaller restores
process launch permission. The error banner uses paired validation colors.
The coordinated release value is in tooling-java/gradle.properties.

### Decisions and Trade-offs

Preserve catalog and editor process boundaries. Changing device dimensions
restores the selected class in a new session and resets transient state.
Keep registration and KnowCodeXML opt-in. The extension version is separate
from the ten Maven coordinates. Java 17 is required to load the new plugin.

### Unexpected Problems and Discoveries

A second Maven package grew the sample from 418 to 868 bytes. Excluding
the previous TCZ restored identical results. On macOS a non-executable
jspawnhelper made an otherwise healthy protoc appear broken. An inherited
JVM options message on stderr separately disrupted Android signing.

### Validation and Measurable Results

Both build tools preserved 1.14 and regenerated TCZ bytes in eight package
locations each. A class-only control produced zero matches. All four generic
producer and consumer combinations passed incremental removal. Median
save-to-frame was 730.70 ms, including 712.43 ms to compilation output.
The selected screen changed in 43.35 ms at median. Both ARM64 programs
rendered the expected 512 by 384 frame in a headless Linux guest.

### Useful Evidence and Examples

Use Z/logs/before and Z/logs/after-final for the silent Maven regression,
Z/contrast.json for four themes, Z/paired-review.json for response times,
and Z/native-agent for guest traces. D means ../deliveries. Open the
examples-8 projects there with repository-8 next to them.

### Limitations, Remaining Work, and Open Questions

Await personal review. Validate the real next KnowCodeXML version, the same
binaries with SDK 7.3.1, desktop and device behavior, mobile installation,
SSH launch and issuer disposition. Keep the fixed registration value out
of all reports. No conclusion about its validity was drawn.

### Possible Article Angles

Use the Maven success false positive and a negative control to explain why
archive-level tests matter for native libraries.

### Suggested Narrative

Follow one library from artifactId to the TCZ digest in the Android nested
archive. Show how a second build catches defects invisible after clean.

### Claims Requiring Human Review

Responsiveness on a physical screen, assistive technology, actual XML use,
mobile deployment, signing rights and public compatibility need direct checks.

Revision 1. Record independent review and failing control on December 23.
Revision 2. Add cross-build repeats and incremental dependency removal.
Revision 3. Qualify the installed package and stop at the local approval gate.
