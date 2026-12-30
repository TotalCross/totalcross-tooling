/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */
package com.totalcross;

import com.totalcross.tooling.build.*;
import com.totalcross.tooling.sdk.SdkInspector;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.*;
import com.totalcross.tooling.jdk.JdkCatalogResolver;
import com.totalcross.tooling.jdk.JdkInstallation;
import com.totalcross.tooling.jdk.JdkRequest;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.project.MavenProject;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import com.totalcross.tooling.cli.ToolingCli;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@Mojo(name = "preview", requiresDependencyResolution = ResolutionScope.COMPILE_PLUS_RUNTIME)
public class TotalCrossPreviewMojo extends AbstractMojo {
    @Parameter
    private String projectDirectory;
    @Parameter(defaultValue = "${project.build.directory}")
    private String buildDirectory;
    @Parameter(property = "totalcross.sdkJar")
    private File sdkJar;
    @Parameter(property = "totalcross.sdkVersion")
    private String sdkVersion;
    @Parameter(defaultValue = "${session.offline}", readonly = true)
    private boolean offline;
    @Parameter(property = "totalcross.mainClass")
    private String mainClass;
    @Parameter(property = "totalcross-preview.noLaunch", defaultValue = "false")
    private boolean noLaunch;
    @Parameter(property = "totalcross.jdkPath")
    private String jdkPath;
    @Parameter(property = "totalcross.platforms")
    private String[] platforms;
    @Parameter(property = "totalcross.deployArguments")
    private String[] deployArguments;
    @Component
    private MavenProject mavenProject;

    @Override public void execute() throws MojoExecutionException {
        try {
            Path project = (projectDirectory == null ? mavenProject.getBasedir().toPath()
                    : Paths.get(projectDirectory)).toAbsolutePath().normalize();
            Path descriptor = Paths.get(buildDirectory == null ? "target" : buildDirectory,
                "totalcross", "preview-session.json").toAbsolutePath().normalize();
            Files.createDirectories(descriptor.getParent());
            SdkInspector.Selection sdk = MavenSdk.select(mavenProject, sdkVersion,
                    sdkJar == null ? null : sdkJar.toPath());
            SdkInspector.validatePreview(sdk);
            getLog().info("TotalCross SDK " + sdk.version() + " from " + MavenSdk.origin(mavenProject, sdk));
            String applicationClass = resolveApplicationClass(project);
            PreviewSessionDescriptor preview = new PreviewSessionDescriptor(1, BuildTool.MAVEN, project, descriptor,
                applicationClass, sdk.version());
            writeProjectModel(project, descriptor, applicationClass, preview, sdk);
            Files.writeString(descriptor, preview.toJson(), StandardCharsets.UTF_8);
            getLog().info("TotalCross preview session ready: " + descriptor);
            if (!noLaunch) launchSharedPreview(project, descriptor);
        } catch (Exception e) {
            throw new MojoExecutionException("Unable to create TotalCross preview session: " + e.getMessage(), e);
        }
    }

    private void writeProjectModel(Path project, Path descriptor, String applicationClass,
        PreviewSessionDescriptor preview, SdkInspector.Selection sdk) throws Exception {
        org.apache.maven.model.Build build = mavenProject.getBuild();
        Path classes = Paths.get(build.getOutputDirectory());
        Path testClasses = Paths.get(build.getTestOutputDirectory());
        List<Path> dependencies = MavenSdk.runtime(mavenProject.getRuntimeClasspathElements(), sdk.jar());
        List<SourceRoot> mainRoots = List.of(new SourceRoot(Paths.get(build.getSourceDirectory())));
        List<SourceRoot> testRoots = List.of(new SourceRoot(Paths.get(build.getTestSourceDirectory())));
        List<ResourceRoot> resources = mavenProject.getResources().stream()
            .map(org.apache.maven.model.Resource::getDirectory).map(Paths::get).map(ResourceRoot::new).toList();
        String sdkVersion = sdk.version();
        String jdk = jdkPath == null || jdkPath.isBlank() ? "catalog:java-17"
            : "explicit:" + Paths.get(jdkPath).toAbsolutePath().normalize();
        ProjectModel model = new ProjectModel(BuildTool.MAVEN, project, mainRoots, testRoots, resources,
            new ClassOutput(classes), new ClassOutput(testClasses), new DependencyClasspath(dependencies), applicationClass,
            sdkVersion, sdkVersion.isBlank() ? "" : "com.totalcross:totalcross-sdk:" + sdkVersion, jdk,
            new JavaCompatibilityPolicy(Runtime.version().feature(), 17, targetJava()), new RetrolambdaPlan(false, "preview uses Java 17"),
            List.of(), values(deployArguments), values(platforms), preview);
        Files.writeString(descriptor.resolveSibling("project-model.json"), new ProjectModelCodec().toJson(model), StandardCharsets.UTF_8);
    }

    private int targetJava() {
        String value = mavenProject.getProperties().getProperty("maven.compiler.release",
            mavenProject.getProperties().getProperty("maven.compiler.target", "17"));
        return value.startsWith("1.") ? Integer.parseInt(value.substring(2)) : Integer.parseInt(value);
    }

    private static List<String> values(String[] source) { return source == null ? List.of() : Arrays.asList(source); }

    private String resolveApplicationClass(Path project) throws Exception {
        if (mainClass != null && !mainClass.trim().isEmpty()) return mainClass.trim();
        String fallback = mavenProject == null || mavenProject.getArtifactId() == null
            ? project.getFileName().toString() : mavenProject.getArtifactId();
        Path output = project.resolve("target/classes");
        if (mavenProject != null && mavenProject.getBuild() != null && mavenProject.getBuild().getOutputDirectory() != null) {
            output = Paths.get(mavenProject.getBuild().getOutputDirectory());
        }
        String discovered = discoverMainClass(output, fallback);
        if (discovered != null) {
            getLog().info("TotalCross main class discovered: " + discovered);
            return discovered;
        }
        return fallback;
    }

    static String discoverMainClass(Path output, String simpleName) throws Exception {
        if (output == null || simpleName == null || !Files.isDirectory(output)) return null;
        String classFile = simpleName + ".class";
        try (Stream<Path> paths = Files.walk(output)) {
            List<String> candidates = paths.filter(Files::isRegularFile)
                .filter(path -> classFile.equals(path.getFileName().toString()))
                .map(output::relativize)
                .map(path -> path.toString().replace(File.separatorChar, '.'))
                .map(path -> path.substring(0, path.length() - ".class".length()))
                .collect(java.util.stream.Collectors.toList());
            if (candidates.size() > 1) {
                throw new IllegalStateException("More than one compiled main class named " + simpleName + " was found: " + candidates);
            }
            return candidates.isEmpty() ? null : candidates.get(0);
        }
    }

    private void launchSharedPreview(Path project, Path descriptor) throws Exception {
        JdkInstallation toolingJdk = JdkCatalogResolver.production(offline).resolve(
            new JdkRequest("17", jdkPath == null || jdkPath.isBlank() ? null : Paths.get(jdkPath), null));
        Path frame = descriptor.resolveSibling("preview-frame.png");
        Path control = descriptor.resolveSibling("preview-control.txt");
        Path log = descriptor.resolveSibling("preview.log");
        Files.deleteIfExists(frame);
        List<String> command = previewCommand(toolingJdk.home(), commandName(), frame, control);
        long pid = launchCoordinator(command, project, log);
        if (!awaitFirstFrame(pid, frame)) throw new IOException("TotalCross preview coordinator exited before its first frame: " + log);
        Files.writeString(descriptor, Files.readString(descriptor).replaceFirst("}$",
            ",\"pid\":" + pid + "}"));
        getLog().info("TotalCross preview coordinator started with PID " + pid + " after first frame");
    }

    protected String commandName() { return "preview"; }

    static List<String> previewCommand(Path toolingJdk, String mode, Path frame, Path control) throws Exception {
        String java = toolingJdk.resolve("bin").resolve(
            System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java").toString();
        List<String> command = new ArrayList<>();
        command.add(java);
        command.addAll(List.of("-cp", ToolingCli.runtimeClasspath(), ToolingCli.class.getName(), mode,
            "--model", frame.resolveSibling("project-model.json").toString(), "--jdk-path", toolingJdk.toString(),
            "--frame-file", frame.toString(), "--control-file", control.toString()));
        return List.copyOf(command);
    }

    private long launchCoordinator(List<String> command, Path project, Path log) throws Exception {
        if (System.getProperty("os.name", "").toLowerCase().startsWith("windows")) {
            Process process = new ProcessBuilder(command).directory(project.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
            return process.pid();
        }
        int logIndex = command.size();
        StringBuilder script = new StringBuilder("nohup \"$0\"");
        for (int index = 1; index < logIndex; index++) script.append(" \"${").append(index).append("}\"");
        script.append(" </dev/null >\"${").append(logIndex).append("}\" 2>&1 & echo $!");
        List<String> shell = new java.util.ArrayList<>();
        shell.add("sh");
        shell.add("-c");
        shell.add(sessionDetachScript(script));
        shell.addAll(command);
        shell.add(log.toString());
        Process launcher = new ProcessBuilder(shell).directory(project.toFile()).redirectErrorStream(true).start();
        try (BufferedReader output = new BufferedReader(new InputStreamReader(launcher.getInputStream(), StandardCharsets.UTF_8))) {
            String value = output.readLine();
            if (!launcher.waitFor(5, TimeUnit.SECONDS)) throw new IOException("Unable to detach TotalCross preview coordinator");
            if (value == null || value.isBlank()) throw new IOException("Detached TotalCross preview coordinator did not return a PID");
            return Long.parseLong(value.trim());
        }
    }

    private static String sessionDetachScript(StringBuilder command) {
        String launcher = System.getProperty("os.name", "").toLowerCase().startsWith("mac")
            && Files.isExecutable(Path.of("/usr/bin/perl"))
            ? "/usr/bin/perl -MPOSIX -e 'POSIX::setsid(); exec @ARGV'"
            : "setsid";
        String value = command.toString();
        return value.replaceFirst("nohup ", "nohup " + launcher + " ");
    }

    private boolean awaitFirstFrame(long pid, Path frame) throws InterruptedException, IOException {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            if (Files.isRegularFile(frame) && Files.size(frame) > 0) return true;
            if (!ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false)) return false;
            Thread.sleep(100);
        }
        ProcessHandle.of(pid).ifPresent(process -> {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        });
        return false;
    }
}
