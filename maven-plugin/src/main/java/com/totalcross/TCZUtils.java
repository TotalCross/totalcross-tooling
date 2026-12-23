/*
 * Copyright (C) 2020-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.totalcross;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;

public class TCZUtils {
    private final Path output;
    private final Path libraries;
    private final Path jar;
    private final Set<Path> totalcrossLibs = new LinkedHashSet<>();
    private String[] additionalFilePaths;

    TCZUtils(MavenProject project) {
        this(Path.of(project.getBuild().getDirectory()), project.getBuild().getFinalName() + ".jar");
    }

    TCZUtils(Path output, String jarName) {
        this.output = output.toAbsolutePath();
        this.libraries = this.output.resolve("totalcross-libs");
        this.jar = this.output.resolve(jarName);
    }

    /** Other producers may choose a library name different from their Maven artifact ID. */
    public boolean extractTCZsFromArtifactDependency(Artifact artifact) throws IOException {
        File file = artifact.getFile();
        if (file == null || !file.isFile() || !file.getName().endsWith(".jar")) return false;
        boolean found = false;
        try (ZipFile archive = new ZipFile(file)) {
            var entries = archive.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !name.endsWith("Lib.tcz") || name.contains("/")) continue;
                if (name.contains("\\") || name.contains(":") || name.contains("\n") || name.contains("\r")
                        || entry.getSize() == 0) {
                    throw new IOException("Invalid TotalCross library in " + file);
                }
                Files.createDirectories(libraries);
                if (Files.isSymbolicLink(libraries)) throw new IOException("Unsafe library directory " + libraries);
                Path destination = libraries.resolve(name);
                if (!totalcrossLibs.add(destination)) throw new IOException("Duplicate TotalCross library " + name);
                try (var input = archive.getInputStream(entry)) {
                    Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
                }
                found = true;
            }
        }
        return found;
    }

    /** Regenerate dependency entries instead of appending to a previous build's list. */
    public boolean includeTCZLibsOnAllPKG() throws IOException {
        Path manifest = output.resolve("all.pkg");
        String prefix = "[L]" + libraries + File.separator;
        List<String> lines = Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)
                ? Files.readAllLines(manifest) : new ArrayList<>();
        removeStaleLibraries(lines);
        boolean generated = lines.removeIf(line -> line.startsWith(prefix));
        if (totalcrossLibs.isEmpty() && !generated) return false;
        if (Files.isSymbolicLink(manifest)) throw new IOException("Unsafe package list " + manifest);
        try (ZipFile archive = new ZipFile(jar.toFile())) {
            var template = archive.getEntry("all.pkg");
            if (template != null) {
                try (var input = archive.getInputStream(template)) {
                    lines.clear();
                    new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(lines::add);
                }
            }
        }
        for (Path tcz : totalcrossLibs) lines.add("[L]" + tcz);
        if (additionalFilePaths != null) {
            for (String path : additionalFilePaths) {
                if (!lines.contains("[L]" + path)) lines.add("[L]" + path);
            }
        }
        if (lines.isEmpty()) Files.deleteIfExists(manifest);
        else Files.write(manifest, lines);
        return !totalcrossLibs.isEmpty();
    }

    // The SDK can leave a library in install/ when an application drops the dependency.
    private void removeStaleLibraries(List<String> previousEntries) throws IOException {
        if (!Files.isDirectory(libraries, LinkOption.NOFOLLOW_LINKS)) return;
        Path install = output.resolve("install");
        try (var previous = Files.newDirectoryStream(libraries, "*Lib.tcz")) {
            for (Path old : previous) {
                if (!previousEntries.contains("[L]" + old) || totalcrossLibs.contains(old)
                        || !Files.isRegularFile(old, LinkOption.NOFOLLOW_LINKS)) continue;
                for (String target : List.of("linux", "linux_arm", "linux_arm64", "macos", "win32")) {
                    Path copy = install.resolve(target).resolve(old.getFileName());
                    if (!Files.isSymbolicLink(install) && !Files.isSymbolicLink(copy.getParent())
                            && Files.isRegularFile(copy, LinkOption.NOFOLLOW_LINKS) && Files.mismatch(old, copy) == -1) {
                        Files.delete(copy);
                    }
                }
                Files.delete(old);
            }
        }
    }

    /** The TotalCross VM recognizes library archives by their Lib.tcz suffix. */
    static String verifyAndFixLibName(String libName) {
        return libName.endsWith("Lib") ? libName : libName + "Lib";
    }

    // The Maven JAR plugin may reuse the enriched artifact on the next package.
    // Never feed the previous TCZ back into tc.Deploy as a resource.
    Path libraryInput(String deployName) throws IOException {
        String entry = deployName + ".tcz";
        try (ZipFile original = new ZipFile(jar.toFile())) {
            if (original.getEntry(entry) == null) return jar;
        }
        Path clean = Files.createTempFile(output, "tc-input-", ".jar");
        try {
            Files.copy(jar, clean, StandardCopyOption.REPLACE_EXISTING);
            try (var zip = FileSystems.newFileSystem(clean)) {
                Files.delete(zip.getPath("/", entry));
            }
            return clean;
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(clean);
            throw failure;
        }
    }

    public void addFileToJar(String path) throws IOException {
        addFileToJar(path, jar.toString());
    }

    /** Update a sibling copy so attachment errors leave the original JAR intact. */
    public void addFileToJar(String path, String zipPath) throws IOException {
        Path tcz = Path.of(path);
        if (!Files.isRegularFile(tcz) || Files.size(tcz) == 0) {
            throw new IOException("Missing or empty TotalCross library: " + tcz);
        }
        Path jar = Path.of(zipPath).toAbsolutePath();
        Path temporary = Files.createTempFile(jar.getParent(), "totalcross-", ".jar");
        try {
            Files.copy(jar, temporary, StandardCopyOption.REPLACE_EXISTING);
            try (var zip = FileSystems.newFileSystem(temporary)) {
                Files.copy(tcz, zip.getPath("/", tcz.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(temporary, jar, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public String[] getAdditionalFilePaths() {
        return additionalFilePaths;
    }

    public void setAdditionalFilePaths(String[] additionalFilePaths) {
        this.additionalFilePaths = additionalFilePaths;
    }
}
