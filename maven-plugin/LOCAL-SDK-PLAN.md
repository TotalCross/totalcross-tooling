<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Select the SDK used by Maven

Maintain this ExecPlan in accordance with `.agent/PLANS.md` at the repository root.

## Purpose / Big Picture

A developer testing an SDK build can compile an application, start Preview
and create a TCZ (TotalCross executable archive) with the chosen JAR.
A separate deployer can be supplied for Java-only prototypes.

## Progress

- [x] 2026-12-30 23:45Z. Inspect package, preview and run, JDK acquisition and stage scripts.
- [x] 2026-12-30 23:46Z. Reproduce a standalone SDK missing from the Maven model.
- [x] 2026-12-30 23:50Z. Add SDK selection and an example with two profiles.
- [x] 2026-12-30 23:54Z. Exercise CLI properties and deployer overrides.
- [x] 2026-12-30 23:55Z. Test the final Maven source and headless Preview.
- [x] 2026-12-30 23:56Z. Complete the final example matrix and reconcile the Editorial Report.

## Surprises & Discoveries

An earlier system-scope build compiled but omitted the selected JAR in
`target/totalcross/project-model.json`. Using Maven's `-f` flag from another
directory also produced the wrong project root. The original deploy command
preferred the JAR in the native distribution. The converter in SDK 7.3.1
needs build identity attributes when generating TCZ metadata. A development
JAR built without these attributes can still supply Java classes alongside
an explicit compatible deployer.

## Decision Log

- 2026-12-30, Maven implementation. Use profiles because Maven resolves dependencies before the plugin starts. A local POM copy keeps the shared POM unchanged.
- 2026-12-30, Maven implementation. Keep a runtime dependency on the compatible POM in the standalone example to restore support libraries without introducing a second SDK.
- 2026-12-30, Maven implementation. Check compiled output for shadowing classes and include the staged application in the deploy classpath. A deployer override leaves application compilation and Preview independent.

## Outcomes & Retrospective

The standalone JAR now appears once in the runtime model. Explicit local
homes work offline. A missing, unverified offline distribution stops
packaging. Headless Preview produced a frame without a native distribution.
The interactive run command requires a graphical desktop. The final
focused test recorded 32 successful packaging and model comparisons.
Four negative cases stopped at the intended checks.

## Context and Orientation

Under `maven-plugin/src/main/java/com/totalcross/`, `TotalCrossMojo` creates
a deploy request. `TotalCrossPreviewMojo` creates the project model read by
the coordinator. `TotalCrossRunMojo` reuses its classpath. Maven excludes
system and provided dependencies from its normal runtime path.

## Plan of Work

Add `MavenSdk.select` and `runtime` to reconcile the resolved project with
the selected SDK. Use these in package, preview and run. Pass the offline
flag to SDK, JDK and Android resolution, including JDK selection for
`TotalCrossRetroLambdaMojo`. Exercise both profiles and compare ARM outputs.

## Concrete Steps

From `maven-plugin/` with JDK 17, Maven 3.9 and a prepared repository
containing the coordinated tooling dependencies, run

    mvn -o -B -ntp -Dmaven.repo.local="$M2" -s "$SETTINGS" -gs "$SETTINGS" \
        -DreleaseMode=true -Dtooling.repository="file://$REPO" -Pinvoker-it clean verify
    python3 examples/local-sdk/verify.py --work "$NEW_DIR" --repository "$M2" \
        --settings "$SETTINGS" --native "$TC_HOME" --jar "$SDK_JAR" --version "$VERSION"

The test prints `BUILD SUCCESS`. The example prints SDK and TCZ digests for
`clean preview` and `incremental run`. See `maven-plugin/README.md` for the
local installation and standalone profile commands.

## Validation and Acceptance

Require one SDK in the model, a matching project directory and identical
application TCZs in the two ARM installation trees. Reject a renamed foreign
JAR and a conflicting SDK. Validate the real first frame separately because
the offline example disables window launch.

## Idempotence and Recovery

Use a fresh work path per run. Leave earlier Maven repositories and SDKs
intact. An unsuccessful test can be repeated in another new directory.
Stop a running preview through the same POM with `mvn totalcross:preview-stop`.

## Artifacts and Notes

In each example directory inspect `clean.log`, `incremental.log`,
`target/totalcross/project-model.json` and `target/install/linux_arm64/App.tcz`.
The isolated qualification workspace retains logs separately from source control.

## Interfaces and Dependencies

`MavenSdk.select(MavenProject, String, Path)` delegates structural inspection
to the coordinated tooling core's `SdkInspector` and returns its `Selection`.
`SdkDistributionResolver.resolve(String, Path, boolean)` handles managed and
explicit native homes. The example needs Python 3 and the standard library.

## Editorial Report

### Editorial Summary

A successful local compile could still lead to a missing runtime dependency
or the wrong converter. The plugin now keeps the chosen SDK across these steps.

### Original Plan versus Actual Outcome

The planned shared selection was implemented. The example also handles
support dependencies and the different-directory case discovered during testing.

### What Changed

See `maven-plugin/examples/local-sdk/pom.xml`, `MavenSdk` and the package,
preview, run and Retrolambda goals. Local paths are selected by properties.

### Decisions and Trade-offs

An explicit profile works with Maven's resolution order. Its system path
belongs in a local application POM. An installed build with a matching POM
remains useful for testing changes to the dependency graph.

### Unexpected Problems and Discoveries

The converter can move its output into platform folders. Compare files in
the distribution trees and check the root TCZ when present.

### Validation and Measurable Results

The commands above exercised 14 JUnit tests and one Maven Invoker project,
all passing. A real offline Preview of a source-compiled SNAPSHOT created
a 320 by 568 frame and stopped through preview-stop. A headless run attempt
reported the graphical desktop requirement. No performance study was conducted.

The example completed 16 clean and 16 incremental builds with a private
copy of the 7.3.1 native distribution. They covered published 7.3.0 and 7.3.1,
a PR 612 JAR, a locally installed SNAPSHOT with the 7.3.0 deployer, and six
source-compiled fixtures in two modes. The fixtures used versions 7.3.1,
7.3.2-SNAPSHOT, 7.3.2-RC1, 7.3.2-local.42, 7.4.0-SNAPSHOT and 7.3.2+abc123.
One set used test manifests with converter identity, the other used the
7.3.1 deployer explicitly. The checks exercise packaging and headless model
creation. Native execution and interactive run are separate checks.

Offline packaging with an empty cache, a foreign JAR, a corrupt archive
and a converter missing its identity all failed as expected.

### Useful Evidence and Examples

`maven-plugin/src/test/java/com/totalcross/MavenSdkTest.java` covers system
scope, duplicates, shadowing and foreign JARs. The Invoker verifier in
`maven-plugin/src/it/preview-model/verify.groovy` checks the project root
and SDK. The example script reports both SDK and application digests.

### Limitations, Remaining Work, and Open Questions

Fixture version labels exercise resolution. They cannot predict the ABI of
future releases. The focused suite used an isolated development build.
Release assembly and broader qualification are coordinated separately.

### Possible Article Angles

For Maven users, show how to test an SDK patch through a local profile.
For plugin authors, explain why a runtime model can lose a compile dependency.

### Suggested Narrative

Start with a successful compile and broken preview. Inspect Maven scopes,
introduce the profile and runtime correction, then compare the two ARM
outputs and explain why a separate converter can be useful.

### Claims Requiring Human Review

Review any claim of future binary compatibility or trust in a CI artifact.
Local structural inspection alone cannot establish either.

Revision 2026-12-30. Added the standalone profile, converter diagnosis,
runtime model checks and headless testing after reproducing the original issue.
