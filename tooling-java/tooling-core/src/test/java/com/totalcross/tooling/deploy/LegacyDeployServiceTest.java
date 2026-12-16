// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0

package com.totalcross.tooling.deploy;

import org.junit.jupiter.api.Test;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyDeployServiceTest {
    @Test
    void runsDeployInHeadlessChildJvmAndWaitsForItsResult() throws Exception {
        Path root = Files.createTempDirectory("legacy-deploy-subprocess-test");
        Path sdk = Files.createDirectories(root.resolve("sdk"));
        Path output = Files.createDirectories(root.resolve("output"));
        Path input = Files.writeString(root.resolve("application.jar"), "input");
        Path probe = output.resolve("deploy-probe.properties");
        Path deployJar = fakeDeployJar(root);
        Path protoc = Files.writeString(root.resolve("protoc"), "tool");
        Path bundletool = Files.writeString(root.resolve("bundletool.jar"), "tool");

        DeployRequest request = new DeployRequest(input, output, sdk, Path.of(System.getProperty("java.home")),
                List.of(DeployPlatform.ANDROID), false, DeployLogLevel.NORMAL, List.of("/probe", probe.toString()));
        DeployToolchain toolchain = new DeployToolchain(List.of(deployJar), protoc, bundletool);
        DeployResult result = new LegacyDeployService(toolchain).deploy(request);

        assertTrue(result.succeeded(), () -> result.diagnostics().toString());
        assertTrue(result.outputs().contains(probe.toAbsolutePath()));
        assertTrue(result.diagnostics().stream().anyMatch(diagnostic -> diagnostic.message().contains("fake deploy output")));

        Properties values = new Properties();
        try (var inputStream = Files.newInputStream(probe)) {
            values.load(inputStream);
        }
        assertNotEquals(ProcessHandle.current().pid(), Long.parseLong(values.getProperty("pid")));
        assertEquals(Long.toString(ProcessHandle.current().pid()), values.getProperty("parentPid"));
        assertEquals("true", values.getProperty("java.awt.headless"));
        assertEquals("true", values.getProperty("apple.awt.UIElement"));
        assertEquals("-1", values.getProperty("stdin"));
        assertEquals(protoc.toAbsolutePath().toString(), values.getProperty(DeployToolchain.PROTOC_PROPERTY));
        assertEquals(bundletool.toAbsolutePath().toString(), values.getProperty(DeployToolchain.BUNDLETOOL_PROPERTY));
        assertTrue(Files.isSameFile(sdk, Path.of(values.getProperty("user.dir"))));
        assertEquals(String.join("|", input.toAbsolutePath().toString(), "-android", "/probe", probe.toString()),
                values.getProperty("arguments"));
    }

    private static Path fakeDeployJar(Path root) throws IOException {
        Path sources = root.resolve("sources/tc");
        Path classes = root.resolve("classes");
        Files.createDirectories(sources);
        Files.createDirectories(classes);
        Path source = sources.resolve("Deploy.java");
        Files.writeString(source, """
                package tc;

                import java.io.OutputStream;
                import java.nio.file.Files;
                import java.nio.file.Path;
                import java.util.Properties;

                public final class Deploy {
                    public static void main(String[] args) throws Exception {
                        Path probe = Path.of(args[args.length - 1]);
                        Properties values = new Properties();
                        values.setProperty("pid", Long.toString(ProcessHandle.current().pid()));
                        values.setProperty("parentPid", Long.toString(ProcessHandle.current().parent().orElseThrow().pid()));
                        values.setProperty("java.awt.headless", System.getProperty("java.awt.headless", ""));
                        values.setProperty("apple.awt.UIElement", System.getProperty("apple.awt.UIElement", ""));
                        values.setProperty("stdin", Integer.toString(System.in.read()));
                        values.setProperty("%s", System.getProperty("%s", ""));
                        values.setProperty("%s", System.getProperty("%s", ""));
                        values.setProperty("user.dir", System.getProperty("user.dir", ""));
                        values.setProperty("arguments", String.join("|", args));
                        try (OutputStream output = Files.newOutputStream(probe)) {
                            values.store(output, null);
                        }
                        System.out.print("fake deploy output");
                    }
                }
                """.formatted(DeployToolchain.PROTOC_PROPERTY, DeployToolchain.PROTOC_PROPERTY,
                DeployToolchain.BUNDLETOOL_PROPERTY, DeployToolchain.BUNDLETOOL_PROPERTY));
        int compileResult = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-d", classes.toString(), source.toString());
        if (compileResult != 0) throw new IOException("Could not compile the fake tc.Deploy class");

        Path jar = root.resolve("fake-deploy.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry("tc/Deploy.class"));
            Files.copy(classes.resolve("tc/Deploy.class"), output);
            output.closeEntry();
        }
        return jar;
    }
}
