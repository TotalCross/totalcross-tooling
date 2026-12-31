// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling;

import static org.junit.jupiter.api.Assertions.*;

import com.totalcross.tooling.build.*;
import com.totalcross.tooling.preview.PreviewConfiguration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonPathsTest {
  @TempDir Path root;

  private PreviewConfiguration read(String text) throws IOException {
    return PreviewConfiguration.read(Files.writeString(root.resolve("totalcross-preview.json"), text), root);
  }

  @Test void readsOnlyTopLevelKeysAndDecodesEachStringOnce() throws Exception {
    var config = read("""
        {"ignored":{"dependencyPaths":["wrong.jar"],"other":[-2.5e+2,true,false,null]},
         "mainWindow":"test.\\u0041pp",
         "launcherArgs":["C:\\\\novo\\\\tools","a\\"b","]","\\u005cn","\\/","\\b\\f\\r\\t"],
         "classOutputPaths":["out"],"resourcePaths":["res"],"classpath":["classes","res"],
         "additionalClasspath":["shared.jar","shared.jar"],
         "dependency\\u0050aths":["SDK [local]/novo.jar","S\\u00e3o \\uD83D\\uDE80.jar","ç.jar"]}
        """);
    assertEquals("test.App", config.mainWindow());
    assertEquals(List.of("C:\\novo\\tools", "a\"b", "]", "\\n", "/", "\b\f\r\t"), config.launcherArgs());
    assertEquals(List.of("classes", "res", "shared.jar", "out", "SDK [local]/novo.jar", "São 🚀.jar", "ç.jar")
        .stream().map(root::resolve).toList(), config.classpath());
  }

  @Test void invalidDocumentsCannotHideSelection() {
    for (String bad : List.of("[]", "{", "{\"classpath\":null}", "{\"classpath\":[4]}",
        "{\"dependencyPaths\":\"sdk.jar\"}", "{\"classpath\":[\"x.jar\",]}",
        "{\"classpath\":[\"sdk.jar\"],\"class\\u0070ath\":[]}", "{\"x\":\"\\q\"}",
        "{\"x\":\"\\u123\"}", "{\"x\":\"\\uD800\"}", "{\"x\":\"\\udc00\"}",
        "{\"x\":\"line\nbreak\"}", "{\"x\":01}", "{\"x\":1.}", "{} trailing")) {
      var error = assertThrows(IOException.class, () -> read(bad), bad);
      assertTrue(error.getMessage().contains("totalcross-preview.json"), error.getMessage());
    }
  }

  @Test void bothBuildToolsRoundTripLiteralAndEscapedPaths() {
    for (BuildTool tool : List.of(BuildTool.GRADLE, BuildTool.MAVEN)) {
      var project = root.resolve("SDK [local] ç 🚀");
      var session = new PreviewSessionDescriptor(1, tool, project, project.resolve("session.json"), "App", "7.3.0");
      var model = new ProjectModel(tool, project, List.of(), List.of(), List.of(),
          new ClassOutput(project), new ClassOutput(project), new DependencyClasspath(List.of(project.resolve("tc.jar"))),
          "App", "7.3.0", "", "", new JavaCompatibilityPolicy(17, 17, 8), new RetrolambdaPlan(false, ""),
          List.of("C:\\novo\\teste", "citação \"x\"\t\r\b\f\n", "\\u1234"), List.of(), List.of(), session);
      var codec = new ProjectModelCodec();
      String json = codec.toJson(model);
      assertFalse(json.chars().anyMatch(c -> c < 32));
      assertEquals(model, codec.fromJson(json));
      assertEquals(model, codec.fromJson(json.replace("🚀", "\\uD83D\\uDE80").replace("ç", "\\u00e7")));
      assertThrows(IllegalArgumentException.class, () -> codec.fromJson(json.replace("🚀", "\\uD800")));
    }
  }
}
