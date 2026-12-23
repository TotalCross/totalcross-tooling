/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

package com.totalcross;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.model.Build;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TCZUtilsTest {
    @TempDir Path output;

    private MavenProject project() {
        MavenProject project = new MavenProject();
        Build build = new Build();
        build.setDirectory(output.toString());
        build.setFinalName("demo");
        project.setBuild(build);
        return project;
    }

    private Path archive(String fileName, String entry, String content) throws IOException {
        Path file = output.resolve(fileName);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return file;
    }

    @Test
    void missingOrEmptyTczCannotSucceedOrDamageJar() throws Exception {
        Path jar = archive("demo.jar", "demo/Example.class", "example");
        byte[] original = Files.readAllBytes(jar);
        TCZUtils utils = new TCZUtils(project());
        Path tcz = output.resolve("ExampleLib.tcz");
        assertThrows(IOException.class, () -> utils.addFileToJar(tcz.toString()));
        Files.createFile(tcz);
        assertThrows(IOException.class, () -> utils.addFileToJar(tcz.toString()));
        assertArrayEquals(original, Files.readAllBytes(jar));
    }

    @Test
    void attachmentFailurePreservesInput() throws Exception {
        Path jar = Files.writeString(output.resolve("demo.jar"), "invalid");
        Path tcz = Files.writeString(output.resolve("ExampleLib.tcz"), "new");
        assertThrows(IOException.class, () -> new TCZUtils(project()).addFileToJar(tcz.toString()));
        assertEquals("invalid", Files.readString(jar));
    }

    private TotalCrossMojo library(String artifactId, String name, String contents) throws Exception {
        MavenProject project = project();
        project.setArtifactId(artifactId);
        TotalCrossMojo plugin = new TotalCrossMojo() {
            @Override
            void deployThroughSharedService(String deployName) throws IOException {
                if (contents != null) Files.writeString(output.resolve(deployName + ".tcz"), contents);
            }
        };
        set(plugin, "mavenProject", project);
        set(plugin, "name", name);
        set(plugin, "totalcrossLib", true);
        set(plugin, "outputDirectory", output.toString());
        set(plugin, "packaging", "jar");
        set(plugin, "finalName", "demo");
        return plugin;
    }

    private static void set(TotalCrossMojo plugin, String name, Object value) throws Exception {
        var field = TotalCrossMojo.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }

    @Test
    void repeatedPackagingDoesNotPassItsPreviousTczToTheDeployer() throws Exception {
        Path jar = archive("demo.jar", "demo/Example.class", "example");
        TCZUtils utils = new TCZUtils(project());
        assertEquals(jar, utils.libraryInput("ExampleLib"));
        utils.addFileToJar(Files.writeString(output.resolve("ExampleLib.tcz"), "previous").toString());
        try (ZipFile source = new ZipFile(utils.libraryInput("ExampleLib").toFile());
             ZipFile original = new ZipFile(jar.toFile())) {
            assertNull(source.getEntry("ExampleLib.tcz"));
            assertNotNull(source.getEntry("demo/Example.class"));
            assertNotNull(original.getEntry("ExampleLib.tcz"));
        }
    }

    @Test
    void missingOutputFailsTheGoal() throws Exception {
        archive("demo.jar", "demo/Example.class", "example");
        TotalCrossMojo plugin = library("Example", null, null);
        MojoExecutionException failure = assertThrows(MojoExecutionException.class, plugin::execute);
        assertTrue(failure.getMessage().contains("ExampleLib.tcz"));
    }

    @Test
    void embedsExactlyOneCurrentLibraryWithTheArtifactName() throws Exception {
        Path jar = archive("demo.jar", "demo/Example.class", "example");
        for (String artifactId : new String[]{"Example", "ExampleLib"}) {
            for (String name : new String[]{null, "OtherName"}) {
                library(artifactId, name, artifactId + name).execute();
                assertEquals(artifactId + name, Files.readString(output.resolve("ExampleLib.tcz")));
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    assertNotNull(zip.getEntry("demo/Example.class"));
                    assertEquals(1, zip.stream().filter(e -> e.getName().endsWith(".tcz")).count());
                    assertArrayEquals(Files.readAllBytes(output.resolve("ExampleLib.tcz")),
                            zip.getInputStream(zip.getEntry("ExampleLib.tcz")).readAllBytes());
                }
            }
        }
    }

    private boolean extract(TCZUtils utils, Path jar) throws IOException {
        DefaultArtifact dependency = new DefaultArtifact("test", "third-party", "1", "compile", "jar",
                null, new DefaultArtifactHandler("jar"));
        dependency.setFile(jar.toFile());
        return utils.extractTCZsFromArtifactDependency(dependency);
    }

    @Test
    void handlesDifferentLibraryAndArtifactNamesAndRemovesOnlyGeneratedCopies() throws Exception {
        archive("demo.jar", "demo/App.class", "app");
        Path library = archive("third-party.jar", "CustomLib.tcz", "content");
        Path ordinary = archive("plain.jar", "ordinary/Plain.class", "java");
        Path extracted = output.resolve("totalcross-libs/CustomLib.tcz");
        Path manifest = output.resolve("all.pkg");
        for (int i = 0; i < 2; i++) {
            TCZUtils utils = new TCZUtils(project());
            assertTrue(extract(utils, library));
            assertFalse(extract(utils, ordinary));
            assertTrue(utils.includeTCZLibsOnAllPKG());
            assertEquals("[L]" + extracted, Files.readString(manifest).strip());
            assertEquals("content", Files.readString(extracted));
        }
        Path linux = Files.createDirectories(output.resolve("install/linux")).resolve("CustomLib.tcz");
        Path arm = Files.createDirectories(output.resolve("install/linux_arm")).resolve("CustomLib.tcz");
        Files.copy(extracted, linux);
        Files.writeString(arm, "different");
        Path unrelated = Files.writeString(extracted.resolveSibling("UnrelatedLib.tcz"), "unrelated");
        TCZUtils next = new TCZUtils(project());
        assertFalse(extract(next, ordinary));
        assertFalse(next.includeTCZLibsOnAllPKG());
        assertFalse(Files.exists(manifest));
        assertFalse(Files.exists(extracted));
        assertFalse(Files.exists(linux));
        assertEquals("different", Files.readString(arm));
        assertEquals("unrelated", Files.readString(unrelated));
    }

    @Test
    void rejectsEmptyOrDuplicateRootLibrariesAndIgnoresNestedEntries() throws Exception {
        TCZUtils utils = new TCZUtils(project());
        assertFalse(extract(utils, archive("nested.jar", "example/NestedLib.tcz", "nested")));
        Path empty = archive("empty.jar", "EmptyLib.tcz", "");
        assertThrows(IOException.class, () -> extract(utils, empty));
        assertTrue(extract(utils, archive("first.jar", "ExampleLib.tcz", "first")));
        Path duplicate = archive("second.jar", "ExampleLib.tcz", "second");
        assertThrows(IOException.class, () -> extract(utils, duplicate));
        assertEquals("first", Files.readString(output.resolve("totalcross-libs/ExampleLib.tcz")));
    }

    @Test
    void preservesEmbeddedPackageEntriesAfterLibraryRemoval() throws Exception {
        archive("demo.jar", "all.pkg", "[L]custom.txt");
        TCZUtils utils = new TCZUtils(project());
        assertTrue(extract(utils, archive("third.jar", "ThirdLib.tcz", "third")));
        assertTrue(utils.includeTCZLibsOnAllPKG());
        Path manifest = output.resolve("all.pkg");
        assertEquals(2, Files.readAllLines(manifest).size());
        assertFalse(new TCZUtils(project()).includeTCZLibsOnAllPKG());
        assertEquals("[L]custom.txt", Files.readString(manifest).strip());
    }
}
