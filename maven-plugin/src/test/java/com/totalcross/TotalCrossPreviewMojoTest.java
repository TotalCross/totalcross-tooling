/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */

package com.totalcross;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class TotalCrossPreviewMojoTest {
    @Test
    void discoversPackagedMainClassFromArtifactName() throws Exception {
        Path output = Files.createTempDirectory("totalcross-preview-classes-");
        try {
            Path mainClass = output.resolve("totalcross/sample/main/TCSample.class");
            Files.createDirectories(mainClass.getParent());
            Files.write(mainClass, new byte[] {0});
            assertEquals("totalcross.sample.main.TCSample", TotalCrossPreviewMojo.discoverMainClass(output, "TCSample"));
        } finally {
            delete(output);
        }
    }

    @Test
    void previewUsesTheSelectedJdkForTheCliAndWorker() throws Exception {
        Path selectedJdk = Path.of("/tmp/selected-jdk");
        List<String> command = TotalCrossPreviewMojo.previewCommand(selectedJdk, "preview",
                Path.of("/tmp/frame.png"), Path.of("/tmp/control.txt"));

        String java = System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java";
        assertEquals(selectedJdk.resolve("bin").resolve(java).toString(), command.get(0));
        assertFalse(command.contains("-Djava.awt.headless=true"));
        assertTrue(command.contains("preview"));
        assertEquals("run", new TotalCrossRunMojo().commandName());
        assertFalse(TotalCrossPreviewMojo.previewCommand(selectedJdk, "run",
                Path.of("/tmp/frame.png"), Path.of("/tmp/control.txt")).contains("-Djava.awt.headless=true"));
        assertEquals("/tmp/project-model.json", command.get(command.indexOf("--model") + 1));
        assertFalse(command.contains("--config"), "Use the project model root for preview configuration");
        assertEquals(selectedJdk.toString(), command.get(command.indexOf("--jdk-path") + 1));
    }

    private static void delete(Path path) throws Exception {
        if (Files.isDirectory(path)) {
            try (java.util.stream.Stream<Path> children = Files.list(path)) {
                children.forEach(child -> {
                    try { delete(child); } catch (Exception e) { throw new RuntimeException(e); }
                });
            }
        }
        Files.deleteIfExists(path);
    }
}
