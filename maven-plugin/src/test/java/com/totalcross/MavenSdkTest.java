// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.ToolProvider;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MavenSdkTest {
    @TempDir Path target;

    private Artifact artifact(String name, String type, String scope, Path file) {
        var result = new DefaultArtifact("com.totalcross", name, "7.3.2-local.42", scope, type, null,
                new DefaultArtifactHandler(type));
        result.setFile(file.toFile());
        return result;
    }

    private MavenProject project(Artifact... artifacts) {
        MavenProject result = new MavenProject();
        result.setArtifacts(new LinkedHashSet<>(List.of(artifacts)));
        return result;
    }

    private Path fixture() throws IOException {
        Path sdk = target.resolve("SDK em português.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(sdk))) {
            for (String type : List.of("MainWindow", "Control")) {
                Path src = target.resolve(type + ".java");
                Files.writeString(src, "package totalcross.ui; public class " + type + " {}");
                assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null,
                        "-proc:none", "-d", target.toString(), src.toString()));
                String name = "totalcross/ui/" + type + ".class";
                jar.putNextEntry(new JarEntry(name));
                Files.copy(target.resolve(name), jar);
                jar.closeEntry();
            }
        }
        return sdk;
    }

    @Test void standaloneJarAndSupportPomSelectOneRuntimeSdk() throws Exception {
        Path sdk = fixture();
        MavenProject maven = project(artifact("totalcross-sdk", "jar", "system", sdk),
                artifact("totalcross-sdk", "pom", "runtime", Files.createFile(target.resolve("support.pom"))));
        var selection = MavenSdk.select(maven, null, sdk);
        assertEquals(sdk, selection.jar());
        assertEquals("7.3.2-local.42", selection.version());
        assertEquals("local systemPath", MavenSdk.origin(maven, selection));
        String classes = target.resolve("classes").toString();
        assertEquals(List.of(Path.of(classes), sdk), MavenSdk.runtime(List.of(classes), sdk));
        assertEquals(List.of(Path.of(classes), sdk), MavenSdk.runtime(List.of(classes, sdk.toString(), sdk.toString()), sdk));
        Path other = Files.copy(sdk, target.resolve("other.jar"));
        assertThrows(IOException.class, () -> MavenSdk.select(maven, null, other));
        MavenProject conflict = project(artifact("totalcross-sdk", "jar", "compile", sdk),
                artifact("mirror", "jar", "runtime", other));
        assertThrows(IllegalArgumentException.class, () -> MavenSdk.select(conflict, null, null));
    }

    @Test void rejectApplicationClassesShadowingTheResolvedSdk() throws Exception {
        Path sdk = fixture();
        MavenProject maven = project(artifact("totalcross-sdk", "jar", "compile", sdk));
        maven.getBuild().setOutputDirectory(target.toString());
        assertThrows(IllegalArgumentException.class, () -> MavenSdk.select(maven, null, null));
    }

    @Test void declaringSdkCoordinatesDoesNotTurnAnUnrelatedJarIntoAnSdk() throws Exception {
        Path jar = target.resolve("totalcross-sdk.jar");
        try (var archive = new JarOutputStream(Files.newOutputStream(jar))) {
            archive.putNextEntry(new JarEntry("other"));
            archive.closeEntry();
        }
        var maven = project(artifact("totalcross-sdk", "jar", "compile", jar));
        assertThrows(IOException.class, () -> MavenSdk.select(maven, null, null));
    }
}
