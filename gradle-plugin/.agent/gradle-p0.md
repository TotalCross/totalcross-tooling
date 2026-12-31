<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Configuration cache and local SDK input

Follow .agent/PLANS.md. All paths below are relative to gradle-plugin.

## Purpose / Big Picture

Consumers should be able to package an app or library, and run the model and preview tasks, with Gradle configuration state saved and reused. Developers should be able to substitute a development SDK JAR without changing shared dependency declarations.

## Progress

- [x] 2026-12-30 23:45 UTC. Reproduce configuration cache failure against the 3.0.0 baseline.
- [x] 2026-12-30 23:50 UTC. Move execution inputs to managed properties. Add local SDK selection.
- [x] 2026-12-30 23:56 UTC. Validate with TestKit, the wrapper and the license checks. Reconcile editorial notes.

## Surprises & Discoveries

With the former plugin, totalcrossProjectModel failed on the first execution with configuration cache enabled. Gradle reported two problems. The implementation also captured runtimeConfiguration on the packaging task and inspected the obsolete resolved configuration API.

## Decision Log

2026-12-30. Resolve Maven SDK identity through lazy artifact metadata and inspect actual files through the shared inspector. Keep dependency resolution deferred and move the task graph wiring to configuration. Do not run developer SDK classes to find a version.

## Outcomes & Retrospective

The 21 focused tests passed. Real SDK exercises included the 7.3.0 and 7.3.1 artifacts, the assembled PR 612 distribution, six local builds, direct files and two isolated repository types. These checks used an interim file repository. Repeat against the final assembled repository before making release claims.

## Context and Orientation

TotalCrossPlugin in src/main/java/com/totalcross/gradle registers tasks for both application and library consumers. TotalCrossPackageTask assembles the input JAR and calls the shared deploy service. ProjectModelTask supplies the descriptor read by the preview and run tasks. The configuration cache serializes the task graph to avoid repeating project configuration.

## Plan of Work

Move project directories, version hints and argument values to managed task properties. Feed selected SDKs to packaging and model generation. Add tests to src/test/java/com/totalcross/gradle/TotalCrossPluginFunctionalTest.java and examples to README.md.

## Concrete Steps

Run from gradle-plugin on JDK 17 with REPO pointing to a fresh local Maven repository of the six 3.0.0 Java modules built from the same checkout.

    bash gradlew --no-daemon --warning-mode all -PreleaseMode=true -PtoolingRepository=file://$REPO test validatePlugins
    python3 tools/check-license-headers.py
    python3 tests/license_headers/test_check_license_headers.py

## Validation and Acceptance

Run the TestKit consumers twice with --configuration-cache --configuration-cache-problems=fail --warning-mode all. Require reuse and no Task.project warning. Confirm dependency ordering using the embedded library TCZ in the multi-project case.

## Idempotence and Recovery

Use isolated consumer and cache directories. Rerun from fresh temporary directories on failure. Do not change published artifacts.

## Artifacts and Notes

Store logs outside the worktree. A successful TestKit assertion checks the second execution for configuration cache reuse.

## Interfaces and Dependencies

Keep both public plugin IDs and the totalcross extension DSL. Use SdkInspector and SdkDistributionResolver from tooling-core for inspection and cache management.

## Editorial Report

### Editorial Summary

A consumer invoking the model and preview stop tasks could not store a Gradle configuration cache entry. The task graph now carries execution inputs as properties. Developers can test locally rebuilt SDK code in a shared application without rewriting its declared coordinates.

### Original Plan versus Actual Outcome

The change covered execution access and late dependency resolution as planned. It also covered conversion, which could query an SDK catalog offline, and the legacy transformer, which could resolve even on a modern SDK.

### What Changed

Under src/main/java/com/totalcross/gradle, TotalCrossPlugin registers inputs for the five task classes. TotalCrossPackageTask and ProjectModelTask inspect the selected runtime SDK. README.md documents the Gradle properties and tests/local_sdk/verify.py builds a disposable offline consumer.

### Decisions and Trade-offs

Use resolution metadata for version hints and inspect actual files after producers finish. The new totalcross.sdkJar property selects the compile and runtime dependency together. The existing totalcrossHome and deploySdkJar options have distinct roles. The override excludes the SDK module, so a file-based project needs its own runtime dependencies or an explicit distribution.

### Unexpected Problems and Discoveries

Configuration cache serialization resolved an internal Retrolambda classpath and previously tried to inspect a sibling JAR before the producer task ran. Conditional dependency registration and the resolution graph eliminated those failures. The bare sdk-build artifact from PR 612 lacked native VMs. Packaging failed with an actionable missing-resource diagnostic and succeeded with the assembled distribution.

### Validation and Measurable Results

The commands above passed on Gradle 9.6.1 and JDK 17 with 14 functional and seven unit tests. The pre-change task sources at 9e45963 contained 18 getProject() calls, ten on execution paths. The changed task sources contain zero. The original model and stop invocation reported two configuration cache problems. Repeated TestKit runs stored and reused entries with warnings enabled for model, preview, run, stop, conversion analysis, assembly and multi-project packaging. The preview tests use the noLaunch option to avoid opening a window. This exercise measured neither speed nor artifact size.

### Useful Evidence and Examples

Run the README's verify.py command once per mode using a fresh output directory. The generated Gradle scripts, build1.log, build2.log and project model show which JAR was used. With a local 7.3.2-SNAPSHOT and the same native home all four dependency modes yielded identical application TCZs. The PR 612 and final 7.3.1 JARs had different hashes while producing the same small fixture's ARM TCZs.

### Limitations, Remaining Work, and Open Questions

The test checks packaged ARM files. Native execution, graphical interaction and release qualification belong to the broader integration suite. Gradle 10 was not tested. Offline module tests use copied POMs with transitive resolution disabled and distribution helper JARs. Javadoc emits missing-comment warnings.

### Possible Article Angles

For plugin authors, show how a sibling library can invalidate eager artifact lookups. For SDK contributors, demonstrate changing one JAR while keeping an explicit native distribution.

### Suggested Narrative

Reproduce the model task failure. Trace the access back to Project, capture properties during configuration, follow the configuration cache through a sibling library build, then compare the deployed application files for each SDK origin.

### Claims Requiring Human Review

Review any broader claims about future Gradle versions, native compatibility between development builds or publication readiness before external use.

## Incremental packaging follow-up

The real 7.3.1 Maven-to-Gradle matrix exposed a repeated Gradle producer input of 868 bytes versus 418 on the first conversion. The copied JAR contained the TCZ attached by the previous invocation when jar was up-to-date. Strip only the producer's TCZ in the private copy before conversion. The functional regression injects the previous attachment and a second resource and verifies the second resource survives. The focused TestKit case passed. The Portal metadata validator also used the project in two execution-time expressions. Capturing the declaration data during task configuration passed the two-run cache test.
