// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0

package com.totalcross.tooling.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.totalcross.tooling.build.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ToolingCliTest {
  @Test
  void sessionFallbackAndConfigKeepEscapedPathsInBothModes(@TempDir Path root) throws Exception {
    Path project = Files.createDirectory(root.resolve("SDK [ç]"));
    Path session = root.resolve("session.json");
    var descriptor = new PreviewSessionDescriptor(1, BuildTool.MAVEN, project, session, "demo.App", "7.3.0");
    Files.writeString(session, descriptor.toJson().replace("ç", "\\u00e7"));
    Path config = project.resolve("totalcross-preview.json");
    for (String mode : List.of("preview", "run")) {
      String[] args = {mode, "--session", session.toString(), "--once", "--offline"};
      Files.writeString(config, "{\"dependencyPaths\":[\"[local]/\\u00e7.jar\"]}");
      IOException missing = assertThrows(IOException.class, () -> ToolingCli.main(args));
      assertTrue(missing.getMessage().contains(project.resolve("[local]/ç.jar").toString()), missing.getMessage());
      Files.writeString(config, "{\"dependencyPaths\":[\"unclosed.jar\"");
      IOException invalid = assertThrows(IOException.class, () -> ToolingCli.main(args));
      assertTrue(invalid.getMessage().contains(config.toString()), invalid.getMessage());
    }
  }

  @Test
  void missingSelectedJarCannotFallThroughToAnotherEntry(@TempDir Path root)
      throws Exception {
    Path removed = root.resolve("SDK São Luís.JAR");
    Path remaining = root.resolve("available.jar");
    try (var zip = new java.util.jar.JarOutputStream(Files.newOutputStream(remaining))) {
      zip.putNextEntry(new java.util.jar.JarEntry("totalcross/ui/MainWindow.class"));
    }
    String separator = java.io.File.pathSeparator;
    for (String mode : List.of("run", "preview")) {
      for (String cp : List.of(removed + separator + remaining, remaining + separator + removed)) {
        requireMissing(root, mode, cp);
      }
      Files.writeString(root.resolve("totalcross-preview.json"),
          "{\"dependencyPaths\":[\"SDK São Luís.JAR\"]}");
      requireMissing(root, mode, remaining.toString());
      Path lib = Files.createDirectories(root.resolve("lib"));
      Files.copy(remaining, lib.resolve("available.jar"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      requireMissing(root, mode, null);
      Files.delete(root.resolve("totalcross-preview.json"));
    }
  }

  private static void requireMissing(Path root, String mode, String cp) {
    var args = new java.util.ArrayList<>(List.of(mode, "--project", root.toString(), "--main",
        "demo.App", "--once", "--offline"));
    if (cp != null) args.addAll(List.of("--classpath", cp));
    IOException error = assertThrows(IOException.class,
        () -> ToolingCli.main(args.toArray(String[]::new)));
    assertTrue(error.getMessage().contains(root.resolve("SDK São Luís.JAR").toString()), error.getMessage());
  }

  @Test
  void removalBetweenDiscoveryAndInspectionKeepsTheSelectedPath(@TempDir Path root) throws Exception {
    Path chosen = Files.createFile(Files.createDirectories(root.resolve("local SDK")).resolve("custom.jar"));
    Path other = Files.createFile(Files.createDirectories(root.resolve("lib")).resolve("other.jar"));
    var paths = ToolingCli.applicationClasspath(root, null, List.of(chosen));
    assertTrue(paths.contains(other));
    Files.delete(chosen);
    assertEquals(paths, ToolingCli.applicationClasspath(root, null, List.of(chosen)));
    IOException error = assertThrows(IOException.class, () -> ToolingCli.selectSdk(paths, null));
    assertTrue(error.getMessage().contains(chosen.toString()), error.getMessage());
  }

  @Test
  void savedModelRequiresItsArchivesForPreviewAndRun(@TempDir Path root) throws Exception {
    Path missing = root.resolve("custom SDK.jar");
    ProjectModel model = new ProjectModel(BuildTool.MAVEN, root, List.of(), List.of(),
        List.of(new ResourceRoot(root.resolve("resources"))), new ClassOutput(root.resolve("classes")),
        new ClassOutput(root.resolve("test-classes")), new DependencyClasspath(List.of(missing)),
        "sample.MainWindow", "7.3.0", "", "catalog:java-17", new JavaCompatibilityPolicy(17, 17, 17),
        new RetrolambdaPlan(false, "modern"), List.of(), List.of(), List.of(),
        new PreviewSessionDescriptor(1, BuildTool.MAVEN, root, root.resolve("session.json"), "sample.MainWindow", "7.3.0"));
    Path saved = Files.writeString(root.resolve("model.json"), new ProjectModelCodec().toJson(model));
    for (String mode : List.of("preview", "run")) {
      IOException error = assertThrows(IOException.class, () -> ToolingCli.main(
          new String[] {mode, "--model", saved.toString(), "--offline", "--once"}));
      assertTrue(error.getMessage().contains(missing.toString()), error.getMessage());
    }
  }

  @Test
  void absentOutputDirectoriesAreOptional(@TempDir Path root) {
    IOException error = assertThrows(IOException.class,
        () -> ToolingCli.main(new String[] {"preview", "--project", root.toString(), "--main", "demo.App",
            "--classpath", root.resolve("empty-output").toString() + java.io.File.pathSeparator + root,
            "--once", "--offline"}));
    assertTrue(error.getMessage().contains("No TotalCross SDK found"), error.getMessage());
  }

  @Test
  void boundedControlQueueBackpressuresWithoutDroppingInputTransitions() throws Exception {
    var queue = new java.util.concurrent.ArrayBlockingQueue<String>(1);
    queue.put("pointer,2,3,1,true");
    var appended = new java.util.concurrent.CountDownLatch(1);
    Thread producer = new Thread(() -> {
      try {
        ToolingCli.ControlLoop.enqueue(queue, "key,65,true,0");
        appended.countDown();
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
      }
    });
    producer.start();
    assertFalse(appended.await(100, java.util.concurrent.TimeUnit.MILLISECONDS));
    assertEquals("pointer,2,3,1,true", queue.take());
    assertTrue(appended.await(2, java.util.concurrent.TimeUnit.SECONDS));
    assertEquals("key,65,true,0", queue.take());
    producer.join();
  }

  @Test
  void controlFileTailerReadsOnlyCompleteAppendedCommandsAndRecoversAfterTruncation() throws Exception {
    Path file = Files.createTempFile("totalcross-control-tail-", ".txt");
    try {
      Files.writeString(file, "stale,ignored\n");
      ControlFileTailer tailer = new ControlFileTailer(file, true);
      Files.writeString(file, "key,65,true,0\n", java.nio.file.StandardOpenOption.APPEND);
      Files.writeString(file, "pointer,1,2,1,true", java.nio.file.StandardOpenOption.APPEND);
      assertEquals(List.of("key,65,true,0"), tailer.readAvailable());
      Files.writeString(file, "\n", java.nio.file.StandardOpenOption.APPEND);
      assertEquals(List.of("pointer,1,2,1,true"), tailer.readAvailable());
      Files.writeString(file, "stop\n");
      assertEquals(List.of("stop"), tailer.readAvailable());
    } finally {
      Files.deleteIfExists(file);
    }
  }

  @Test
  void outputWatcherNotifiesForClassAndResourceChanges() throws Exception {
    Path project = Files.createTempDirectory("totalcross-output-watch-");
    Path classes = Files.createDirectories(project.resolve("build/classes"));
    Path resources = Files.createDirectories(project.resolve("src/main/resources"));
    Path library = Files.createFile(project.resolve("model.jar"));
    ProjectModel model = new ProjectModel(BuildTool.GRADLE, project, List.of(), List.of(),
        List.of(new ResourceRoot(resources)), new ClassOutput(classes), new ClassOutput(project.resolve("test-classes")),
        new DependencyClasspath(List.of(library)), "sample.MainWindow", "7.3.0", "", "catalog:java-17",
        new JavaCompatibilityPolicy(17, 17, 17), new RetrolambdaPlan(false, "modern"), List.of(), List.of(), List.of(),
        new PreviewSessionDescriptor(1, BuildTool.GRADLE, project, project.resolve("preview-session.json"), "sample.MainWindow", "7.3.0"));
    java.util.concurrent.CountDownLatch changed = new java.util.concurrent.CountDownLatch(1);
    try (ProjectOutputWatcher watcher = new ProjectOutputWatcher(model, path -> changed.countDown())) {
      watcher.start();
      Files.writeString(classes.resolve("MainWindow.class"), "class");
      assertTrue(changed.await(5, java.util.concurrent.TimeUnit.SECONDS));
      java.util.concurrent.CountDownLatch resourceChanged = new java.util.concurrent.CountDownLatch(1);
      var artifacts = new java.util.concurrent.LinkedBlockingQueue<Path>();
      try (ProjectOutputWatcher dependencyWatcher = new ProjectOutputWatcher(model, artifacts::add)) {
        dependencyWatcher.start();
        Files.writeString(project.resolve("unrelated.jar"), "ignored");
        Files.writeString(library, "updated");
        assertEquals(library, artifacts.poll(5, java.util.concurrent.TimeUnit.SECONDS));
      }
      // A second watcher confirms that the resource root is registered too.
      try (ProjectOutputWatcher resourceWatcher = new ProjectOutputWatcher(model, path -> resourceChanged.countDown())) {
        resourceWatcher.start();
        Files.writeString(resources.resolve("screen.txt"), "resource");
        assertTrue(resourceChanged.await(5, java.util.concurrent.TimeUnit.SECONDS));
      }
    } finally {
      try (var files = Files.walk(project)) {
        files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
      }
    }
  }

  @Test
  void missingOutputRootsDoNotWatchProjectAncestorsAndAreObservedWhenCreated() throws Exception {
    Path project = Files.createTempDirectory("totalcross-output-roots-");
    Path classes = project.resolve("build/classes/java/main");
    Path resources = project.resolve("src/main/resources");
    ProjectModel model = new ProjectModel(BuildTool.MAVEN, project, List.of(), List.of(),
        List.of(new ResourceRoot(resources)), new ClassOutput(classes), new ClassOutput(project.resolve("target/test-classes")),
        new DependencyClasspath(List.of()), "sample.MainWindow", "7.3.0", "", "catalog:java-17",
        new JavaCompatibilityPolicy(17, 17, 17), new RetrolambdaPlan(false, "modern"), List.of(), List.of(), List.of(),
        new PreviewSessionDescriptor(1, BuildTool.MAVEN, project, project.resolve("preview-session.json"), "sample.MainWindow", "7.3.0"));
    var changed = new java.util.concurrent.CountDownLatch(1);
    var recreated = new java.util.concurrent.CountDownLatch(1);
    java.util.concurrent.atomic.AtomicInteger notifications = new java.util.concurrent.atomic.AtomicInteger();
    try (ProjectOutputWatcher watcher = new ProjectOutputWatcher(model, path -> {
      if (notifications.getAndIncrement() == 0) changed.countDown();
      else recreated.countDown();
    })) {
      watcher.start();
      Files.createDirectories(project.resolve("docs"));
      Files.writeString(project.resolve("docs/readme.txt"), "unrelated");
      assertFalse(changed.await(350, java.util.concurrent.TimeUnit.MILLISECONDS));
      Files.createDirectories(classes);
      Files.writeString(classes.resolve("MainWindow.class"), "class");
      assertTrue(changed.await(5, java.util.concurrent.TimeUnit.SECONDS));
      try (var files = Files.walk(project.resolve("build"))) {
        files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
      }
      Thread.sleep(300);
      Files.createDirectories(classes);
      Files.writeString(classes.resolve("MainWindow.class"), "class2");
      assertTrue(recreated.await(5, java.util.concurrent.TimeUnit.SECONDS));
    } finally {
      try (var files = Files.walk(project)) {
        files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
      }
    }
  }

  @Test
  void buildsTheWorkerJavaCommandFromTheSelectedHome() {
    String executable = ToolingCli.javaExecutable(Path.of("/tmp/selected-jdk"));
    String name = System.getProperty("os.name", "").toLowerCase().startsWith("windows") ? "java.exe" : "java";
    assertEquals(Path.of("/tmp/selected-jdk", "bin", name).toString(), executable);
  }

  @Test
  void makesOnlyPreviewWorkersHeadless() throws Exception {
    Path selectedJdk = Path.of("/tmp/selected-jdk");
    List<String> preview = ToolingCli.workerCommand(selectedJdk, true);
    List<String> run = ToolingCli.workerCommand(selectedJdk, false);

    assertTrue(preview.contains("-Djava.awt.headless=true"));
    assertFalse(run.contains("-Djava.awt.headless=true"));
    assertEquals(com.totalcross.tooling.worker.PreviewWorkerMain.class.getName(), preview.get(preview.size() - 1));
  }

  @Test
  void usesTheModelClasspathWithoutDirectoryDiscovery() {
    Path project = Path.of("/tmp/model-project");
    ProjectModel model = new ProjectModel(BuildTool.GRADLE, project, List.of(), List.of(),
        List.of(new ResourceRoot(project.resolve("resources"))), new ClassOutput(project.resolve("classes")),
        new ClassOutput(project.resolve("test-classes")), new DependencyClasspath(List.of(project.resolve("dependency.jar"))),
        "sample.MainWindow", "7.3.0", "com.totalcross:totalcross-sdk:7.3.0", "catalog:java-17",
        new JavaCompatibilityPolicy(17, 17, 17), new RetrolambdaPlan(false, "modern"), List.of(), List.of(), List.of(),
        new PreviewSessionDescriptor(1, BuildTool.GRADLE, project, project.resolve("preview-session.json"), "sample.MainWindow", "7.3.0"));

    assertEquals(String.join(java.io.File.pathSeparator, project.resolve("classes").toString(), project.resolve("resources").toString(),
        project.resolve("dependency.jar").toString()), ToolingCli.modelClasspath(model));
  }

  @Test
  void runtimeClasspathIncludesEachPublishedToolingModuleOnce() throws Exception {
    String[] entries = ToolingCli.runtimeClasspath().split(java.util.regex.Pattern.quote(java.io.File.pathSeparator));
    Set<String> locations = new HashSet<>(Arrays.asList(entries));
    assertEquals(entries.length, locations.size());
    assertTrue(locations.contains(codeSource(ToolingCli.class)));
    assertTrue(locations.contains(codeSource(ProjectModelCodec.class)));
    assertTrue(locations.contains(codeSource(com.totalcross.tooling.conversion.inference.ProjectConversionAnalyzer.class)));
    assertTrue(locations.contains(codeSource(com.totalcross.tooling.host.PreviewHost.class)));
    assertTrue(locations.contains(codeSource(com.totalcross.tooling.worker.PreviewWorkerMain.class)));
    assertTrue(locations.contains(codeSource(com.totalcross.tooling.protocol.ProtocolCodec.class)));
  }

  @Test
  void forkedCliStartsWithOnlyTheReturnedRuntimeClasspath() throws Exception {
    Process process = new ProcessBuilder(javaExecutable(), "-cp", ToolingCli.runtimeClasspath(),
        ToolingCli.class.getName(), "--help").redirectErrorStream(true).start();
    String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    assertEquals(0, process.waitFor());
    assertTrue(output.contains("usage: totalcross-tooling"), output);
  }

  @Test
  void forkedPreviewReadsAProjectModelBeforeStartingTheWorker() throws Exception {
    Path project = Files.createTempDirectory("totalcross-cli-model-");
    try {
      Path classes = project.resolve("build/classes/java/main");
      Files.createDirectories(classes);
      Path modelFile = project.resolve("build/totalcross/project-model.json");
      Files.createDirectories(modelFile.getParent());
      ProjectModel model = new ProjectModel(BuildTool.GRADLE, project, List.of(), List.of(), List.of(),
          new ClassOutput(classes), new ClassOutput(project.resolve("build/classes/java/test")),
          new DependencyClasspath(List.of()), "example.MainWindow", "7.3.0",
          "com.totalcross:totalcross-sdk:7.3.0", "catalog:java-17",
          new JavaCompatibilityPolicy(17, 17, 17), new RetrolambdaPlan(false, "modern"), List.of(), List.of(), List.of(),
          new PreviewSessionDescriptor(1, BuildTool.GRADLE, project, modelFile, "example.MainWindow", "7.3.0"));
      Files.writeString(modelFile, new ProjectModelCodec().toJson(model));

      Process process = new ProcessBuilder(javaExecutable(), "-cp", ToolingCli.runtimeClasspath(),
          ToolingCli.class.getName(), "preview", "--model", modelFile.toString(), "--project", project.toString(),
          "--classpath", classes.toString(), "--jdk-path", System.getProperty("java.home"), "--once")
          .redirectErrorStream(true).start();
      String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      assertTrue(process.waitFor() != 0, output);
      assertFalse(output.contains("NoClassDefFoundError"), output);
      assertFalse(output.contains("ProjectModelCodec"), output);
    } finally {
      try (var files = Files.walk(project)) { files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete()); }
    }
  }

  @Test
  void analyzes_a_non_gradle_project_through_the_shared_conversion_module() throws Exception {
    Path project = Files.createTempDirectory("totalcross-convert-cli-");
    try {
      Path source = project.resolve("App.java");
      Files.writeString(source, "public class App extends totalcross.ui.MainWindow {}");
      Files.writeString(project.resolve("legacy.sh"), "java totalcross.Launcher 7.6.0\n");
      assertEquals(1, ConvertProjectCommand.analyze(project).mainWindowCandidates().size());
      assertEquals(0, Files.list(project).filter(path -> path.getFileName().toString().equals("src")).count());
    } finally {
      try (var files = Files.walk(project)) { files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete()); }
    }
  }

  @Test
  void applies_only_a_saved_plan_that_still_matches_the_project() throws Exception {
    Path project = Files.createTempDirectory("totalcross-convert-apply-");
    try {
      Path source = project.resolve("App.java");
      Files.writeString(source, "public class App extends totalcross.ui.MainWindow {}");
      Files.writeString(project.resolve("legacy.sh"), "java totalcross.Launcher 7.6.0\n");
      Path plan = Files.createTempFile("totalcross-convert-apply-plan-", ".json");
      Files.writeString(plan, new com.totalcross.tooling.conversion.plan.ConversionPlanCodec().toJson(ConvertProjectCommand.analyze(project)));
      var result = ConvertProjectCommand.apply(plan);
      assertEquals(1, result.movedFiles());
      assertEquals(false, Files.exists(source));
      assertEquals(true, Files.exists(project.resolve("build.gradle")));
      assertEquals(true, Files.isExecutable(project.resolve("gradlew")));
      assertEquals(1, new com.totalcross.tooling.conversion.transaction.ProjectConversionTransaction().rollback(result.journal()));
      assertEquals(true, Files.exists(source));
      assertEquals(false, Files.exists(project.resolve("build.gradle")));
      assertEquals(false, Files.exists(project.resolve("gradlew")));
      Files.deleteIfExists(plan);
    } finally {
      try (var files = Files.walk(project)) { files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete()); }
    }
  }

  @Test
  void bootstraps_a_non_gradle_project_through_the_public_cli_commands() throws Exception {
    Path project = Files.createTempDirectory("totalcross-cli-bootstrap-");
    Path plan = Files.createTempFile("totalcross-cli-bootstrap-plan-", ".json");
    try {
      Path source = project.resolve("App.java");
      Files.writeString(source, "public class App extends totalcross.ui.MainWindow {}");
      Files.writeString(project.resolve("legacy.sh"), "java totalcross.Launcher 7.6.0\n");
      String analysis = capture(() -> ToolingCli.main(new String[] {"convert-project", "analyze", "--project", project.toString(), "--plan", plan.toString()}));
      assertTrue(analysis.contains("\"event\":\"conversion-plan\""));
      String applied = capture(() -> ToolingCli.main(new String[] {"convert-project", "apply", "--plan", plan.toString()}));
      String journal = applied.replaceFirst(".*\\\"journal\\\":\\\"([^\\\"]+)\\\".*", "$1").trim();
      assertTrue(applied.contains("\"event\":\"conversion-applied\""));
      assertFalse(Files.exists(source));
      assertTrue(Files.isRegularFile(project.resolve("build.gradle")));
      String rollback = capture(() -> ToolingCli.main(new String[] {"convert-project", "rollback", "--journal", journal}));
      assertTrue(rollback.contains("\"event\":\"conversion-rolled-back\""));
      assertTrue(Files.isRegularFile(source));
      assertFalse(Files.exists(project.resolve("build.gradle")));
    } finally {
      Files.deleteIfExists(plan);
      try (var files = Files.walk(project)) { files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete()); }
    }
  }

  private static String capture(ThrowingRunnable command) throws Exception {
    PrintStream previous = System.out;
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    try { System.setOut(new PrintStream(output)); command.run(); return output.toString(); }
    finally { System.setOut(previous); }
  }

  private static String javaExecutable() {
    String name = System.getProperty("os.name", "").toLowerCase().startsWith("win") ? "java.exe" : "java";
    return Path.of(System.getProperty("java.home"), "bin", name).toString();
  }

  private static String codeSource(Class<?> type) throws Exception {
    return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI())
        .toAbsolutePath().normalize().toString();
  }

  @FunctionalInterface private interface ThrowingRunnable { void run() throws Exception; }
}
