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
- [ ] Verify migration and task routing.
- [ ] Check SDK issue 607, the installed extension, delivery hashes and report.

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

Baseline reproduced. Review candidate hashes and result boundaries before closing.

## Editorial Report

Record the gap between a successful build and a consumable library.

Revision 1. Open C.2 after the independent review and record the failing control.

Revision 2. The first repeat run grew from 418 to 868 bytes by nesting
the previous TCZ. With 28450ab both producers generate the same bytes on
every run. Z/logs/matrix-b and Z/logs/know record application coverage.
