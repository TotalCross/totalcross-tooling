// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import static org.junit.jupiter.api.Assertions.*;

import com.totalcross.tooling.compatibility.JavaCompatibilityPolicy;
import com.totalcross.tooling.deploy.DeployPlatform;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.*;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SdkInspectorTest {
    @TempDir Path root;

    private Path fixture(String version, int abi) throws IOException {
        Path classes = root.resolve("classes");
        Files.createDirectories(classes);
        Path control = root.resolve("Control.java"), window = root.resolve("MainWindow.java");
        Path deploy = root.resolve("Deploy.java");
        Files.writeString(control, "package totalcross.ui; public class Control {}");
        Files.writeString(window, "package totalcross.ui; public class MainWindow extends Control {"
                + "static { if (System.nanoTime()!=0) throw new AssertionError(); } }");
        Files.writeString(deploy, "package tc; public class Deploy {public static void main(String[] a) {}}");
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null,null,null,"-proc:none",
                "-d",classes.toString(),control.toString(),window.toString(),deploy.toString()));
        Path path = root.resolve("SDK São Luís " + version + "-" + abi + ".jar");
        Manifest manifest = new Manifest();
        Attributes attrs = manifest.getMainAttributes();
        attrs.putValue("Manifest-Version","1.0");
        attrs.putValue("Implementation-Title","TotalCross SDK");
        attrs.putValue("Implementation-Version",version);
        attrs.putValue("TotalCross-Runtime-ABI",Integer.toString(abi));
        try (var out = new JarOutputStream(Files.newOutputStream(path),manifest)) {
            if (version.equals("7.3.2-dev")) {
                out.putNextEntry(new JarEntry("tc/tools/provenance/BuildIdentity.class"));
                out.closeEntry();
            }
            for (String name : List.of("tc/Deploy.class","totalcross/ui/Control.class","totalcross/ui/MainWindow.class")) {
                out.putNextEntry(new JarEntry(name));
                Files.copy(classes.resolve(name),out);
                out.closeEntry();
            }
        }
        return path;
    }

    @Test void intermediateVersionsAndUninitializedClasses() throws Exception {
        for (String version : List.of("7.3.1","7.3.2-SNAPSHOT","7.3.2-RC1","7.3.2-local.42",
                                      "7.4.0-SNAPSHOT","7.3.2+abc123","10.2.0")) {
            var jar = fixture(version,1);
            var sdk = SdkInspector.select(List.of(jar,jar),null);
            assertEquals(version,sdk.version());
            assertFalse(JavaCompatibilityPolicy.usesJdk11(version));
            assertThrows(IOException.class, () -> SdkInspector.validatePreview(sdk));
        }
    }

    @Test void rejectConflictsCorruptionAndNonSdk() throws Exception {
        var one = fixture("7.3.1",1);
        var two = fixture("7.3.2-local.42",1);
        assertThrows(IllegalArgumentException.class, () -> SdkInspector.select(List.of(one,two),null));
        var fake = root.resolve("totalcross-sdk.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(fake))) {
            jar.putNextEntry(new JarEntry("placeholder"));
        }
        assertThrows(IOException.class, () -> SdkInspector.select(List.of(fake),"7.3.1"));
        Files.writeString(fake,"corrupt");
        assertThrows(IOException.class, () -> SdkInspector.select(List.of(fake),null));
    }

    @Test void localPairingRequiresOptInAndCompatibleAbi() throws Exception {
        var dev = SdkInspector.select(List.of(fixture("7.4.0-SNAPSHOT",1)),null);
        var nativeJar = Files.createDirectories(root.resolve("dist")).resolve("totalcross-sdk.jar");
        Files.copy(fixture("7.3.1",1),nativeJar);
        assertThrows(IOException.class, () -> SdkInspector.deployClasspath(dev,root,null,false,List.of()));
        assertEquals(List.of(dev.jar()), SdkInspector.deployClasspath(dev,root,null,true,List.of()));
        assertThrows(IOException.class, () -> SdkInspector.deployClasspath(dev,root,null,true,List.of(DeployPlatform.LINUX)));
        var raw = SdkInspector.select(List.of(fixture("7.3.2-dev",1)),null);
        assertTrue(assertThrows(IOException.class, () -> SdkInspector.deployClasspath(raw,root,null,true,List.of()))
                .getMessage().contains("deploySdkJar"));
        assertEquals(List.of(nativeJar), SdkInspector.deployClasspath(raw,root,nativeJar,true,List.of()));
        var bad = fixture("7.3.1",2);
        assertThrows(IOException.class, () -> SdkInspector.deployClasspath(dev,root,bad,true,List.of()));
        var legacy = SdkInspector.select(List.of(fixture("7.2.2",1)),null);
        assertThrows(IOException.class, () -> SdkInspector.validatePreview(legacy));
        assertThrows(IOException.class, () -> SdkInspector.deployClasspath(legacy,root,null,true,List.of()));
    }
}
