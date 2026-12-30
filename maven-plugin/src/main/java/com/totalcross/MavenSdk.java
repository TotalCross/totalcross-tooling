// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross;

import com.totalcross.tooling.sdk.SdkInspector;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;

/** Select only SDKs actually resolved by Maven, including system-scope development builds. */
final class MavenSdk {
    private MavenSdk() {}

    static SdkInspector.Selection select(MavenProject project, String versionHint, Path expected)
            throws IOException {
        Set<Path> paths = new LinkedHashSet<>();
        String classes = project.getBuild().getOutputDirectory();
        if (classes != null) paths.add(Path.of(classes));
        Path sdkDependency = null;
        for (Artifact artifact : project.getArtifacts()) {
            if (artifact.getFile() == null || "pom".equals(artifact.getType())) continue;
            Path path = artifact.getFile().toPath();
            paths.add(path);
            if ("com.totalcross".equals(artifact.getGroupId())
                    && "totalcross-sdk".equals(artifact.getArtifactId()) && artifact.getClassifier() == null) {
                sdkDependency = path;
                if (versionHint == null || versionHint.isBlank()) versionHint = artifact.getBaseVersion();
            }
        }
        SdkInspector.Selection selection = SdkInspector.select(paths, versionHint);
        if (sdkDependency != null && !Files.isSameFile(selection.jar(), sdkDependency)) {
            throw new IOException("Resolved com.totalcross:totalcross-sdk does not match the detected SDK");
        }
        if (expected != null && !Files.isSameFile(selection.jar(), expected)) {
            throw new IOException("totalcross.sdkJar must select the compile dependency. "
                    + "Use a Maven profile with systemPath or specify the matching SDK dependency.");
        }
        return selection;
    }

    static String origin(MavenProject project, SdkInspector.Selection selection) throws IOException {
        for (Artifact artifact : project.getArtifacts()) {
            if (Artifact.SCOPE_SYSTEM.equals(artifact.getScope()) && artifact.getFile() != null
                    && Files.isSameFile(artifact.getFile().toPath(), selection.jar())) return "local systemPath";
        }
        return "Maven dependency";
    }

    /** Maven excludes provided and system dependencies from its runtime classpath. */
    static List<Path> runtime(List<String> elements, Path sdk) throws IOException {
        Set<Path> result = new LinkedHashSet<>();
        for (String element : elements) {
            Path path = Path.of(element).toAbsolutePath().normalize();
            if (!Files.exists(path) || !Files.isSameFile(path, sdk)) result.add(path);
        }
        result.add(sdk);
        return List.copyOf(result);
    }
}
