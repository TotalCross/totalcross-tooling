// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0

package com.totalcross.tooling.deploy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runs legacy deployment in a disposable JVM. */
public final class LegacyDeployService implements DeployService {
    private static final int OUTPUT_LIMIT = 1024 * 1024;
    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(10);
    private final DeployToolchain toolchain;
    private final Duration timeout;

    public LegacyDeployService(DeployToolchain toolchain) {
        this(toolchain, DEFAULT_TIMEOUT);
    }

    public LegacyDeployService(DeployToolchain toolchain, Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Deployment timeout must be positive");
        }
        this.toolchain = toolchain;
        this.timeout = timeout;
    }

    @Override
    public DeployResult deploy(DeployRequest request) {
        List<DeployDiagnostic> diagnostics = new ArrayList<>();
        Map<Path, String> before = snapshot(request.outputDirectory());
        try {
            ProcessBuilder builder = new ProcessBuilder(command(request));
            builder.directory(request.sdkInstallation().toFile());
            builder.redirectErrorStream(true);
            Process process = builder.start();
            process.getOutputStream().close();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            AtomicBoolean truncated = new AtomicBoolean();
            Thread reader = new Thread(() -> drain(process, output, truncated), "totalcross-deploy-output");
            reader.setDaemon(true);
            reader.start();
            boolean finished;
            try {
                finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
                if (!finished) {
                    stop(process);
                    diagnostics.add(error("Deployment timed out after " + timeout));
                }
            } catch (InterruptedException interrupted) {
                stop(process);
                Thread.currentThread().interrupt();
                diagnostics.add(error("Deployment was interrupted"));
                addOutput(diagnostics, output, truncated.get());
                return result(1, before, request, diagnostics);
            }
            try { reader.join(2000); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                diagnostics.add(error("Interrupted while collecting deployment output"));
                return result(1, before, request, diagnostics);
            }
            addOutput(diagnostics, output, truncated.get());
            int code = finished ? process.exitValue() : 1;
            if (finished && code != 0) diagnostics.add(error("Deployment exited with code " + code));
            if (finished && code == 0) {
                List<Path> missing = requiredArtifacts(request).stream()
                        .filter(path -> !changedSince(path, before) && !sameRuntime(path, request)).toList();
                if (!missing.isEmpty()) {
                    diagnostics.add(error("Deployment exited successfully but did not produce current artifacts: "
                            + String.join(", ", missing.stream().map(Path::toString).toList())
                            + ". Check that the input JAR contains a MainWindow class whose name matches the JAR filename."));
                    code = 1;
                }
            }
            return result(code, before, request, diagnostics);
        } catch (Exception failure) {
            diagnostics.add(error(failure.getMessage() == null ? failure.toString() : failure.getMessage()));
            return result(1, before, request, diagnostics);
        }
    }

    private List<String> command(DeployRequest request) throws IOException {
        Path javaExecutable = request.toolingJdk().resolve("bin").resolve(isWindows() ? "java.exe" : "java");
        if (!Files.isRegularFile(javaExecutable)) throw new IOException("Tooling JDK java executable is missing: " + javaExecutable);
        List<String> args = new ArrayList<>();
        args.add(javaExecutable.toAbsolutePath().toString());
        args.add("-Djava.awt.headless=true");
        args.add("-Dapple.awt.UIElement=true");
        if (request.platforms().contains(DeployPlatform.ANDROID)) {
            Path protoc = toolchain.protoc();
            Path bundletool = toolchain.bundletool();
            if ((protoc == null) != (bundletool == null)) throw new IOException("Both Android deploy tools must be resolved together");
            if (protoc == null) {
                var fallback = new LegacyAndroidToolFallback().find(request.sdkInstallation(), request.toolingJdk());
                if (fallback.isEmpty()) throw new IOException("No verified Android deploy tools are available");
                protoc = fallback.get().protoc();
                bundletool = fallback.get().bundletool();
            }
            if (!Files.isRegularFile(protoc) || !Files.isRegularFile(bundletool)) throw new IOException("Resolved Android deploy tools are missing");
            args.add("-D" + DeployToolchain.PROTOC_PROPERTY + "=" + protoc.toAbsolutePath());
            args.add("-D" + DeployToolchain.BUNDLETOOL_PROPERTY + "=" + bundletool.toAbsolutePath());
        }
        args.add("-cp");
        args.add(String.join(java.io.File.pathSeparator, toolchain.artifacts().stream()
                .map(path -> path.toAbsolutePath().normalize().toString()).toList()));
        args.add("tc.Deploy");
        args.addAll(arguments(request));
        return args;
    }

    private static List<String> arguments(DeployRequest request) {
        List<String> args = new ArrayList<>();
        args.add(request.inputArtifact().toAbsolutePath().toString());
        request.platforms().forEach(platform -> args.add(platform.argument()));
        args.addAll(request.legacyOptions());
        if (request.logLevel() == DeployLogLevel.VERBOSE) args.add("/v");
        if (request.logLevel() == DeployLogLevel.DEBUG) args.addAll(List.of("/log-level", "debug"));
        return args;
    }

    private static void drain(Process process, ByteArrayOutputStream output, AtomicBoolean truncated) {
        byte[] buffer = new byte[8192];
        try (var input = process.getInputStream()) {
            int count;
            while ((count = input.read(buffer)) >= 0) synchronized (output) {
                int retain = Math.min(count, Math.max(0, OUTPUT_LIMIT - output.size()));
                output.write(buffer, 0, retain);
                if (retain < count) truncated.set(true);
            }
        } catch (IOException ignored) { }
    }

    private static void addOutput(List<DeployDiagnostic> diagnostics, ByteArrayOutputStream output,
                                  boolean truncated) {
        synchronized (output) {
            if (output.size() > 0 || truncated) {
                String text = output.toString(java.nio.charset.StandardCharsets.UTF_8);
                if (truncated) text += "\n[deployment output truncated at 1048576 bytes]";
                diagnostics.add(new DeployDiagnostic(DeployDiagnostic.Severity.INFO, text));
            }
        }
    }

    private static void stop(Process process) {
        if (!process.isAlive()) return;
        List<ProcessHandle> descendants = process.descendants().toList();
        descendants.forEach(ProcessHandle::destroy);
        process.destroy();
        try { if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly(); }
        catch (InterruptedException ignored) { process.destroyForcibly(); Thread.currentThread().interrupt(); }
        descendants.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
    }

    private static DeployDiagnostic error(String message) {
        return new DeployDiagnostic(DeployDiagnostic.Severity.ERROR, message);
    }

    private static DeployResult result(int code, Map<Path, String> before, DeployRequest request,
                                       List<DeployDiagnostic> diagnostics) {
        List<Path> after = files(request.outputDirectory()).stream()
                .filter(path -> changedSince(path, before)).toList();
        return new DeployResult(code, after, diagnostics);
    }

    private static List<Path> requiredArtifacts(DeployRequest request) {
        String name = request.inputArtifact().getFileName().toString().replaceFirst("(?i)\\.jar$", "");
        List<String> options = request.legacyOptions();
        for (int i = 0; i + 1 < options.size(); i++) {
            if (options.get(i).equalsIgnoreCase("/n")) name = options.get(++i).replaceFirst("(?i)\\.tcz$", "");
        }
        Path output = request.outputDirectory();
        if (request.library() || request.platforms().isEmpty()) return List.of(output.resolve(name + ".tcz"));
        List<Path> required = new ArrayList<>();
        Path install = output.resolve("install");
        for (DeployPlatform platform : request.platforms()) {
            switch (platform) {
                case WIN32 -> desktop(required, install.resolve("win32"), name, ".exe", "tcvm.dll");
                case LINUX -> desktop(required, install.resolve("linux"), name, "", "libtcvm.so");
                case LINUX_ARM -> {
                    desktop(required, install.resolve("linux_arm"), name, "", "libtcvm.so");
                    desktop(required, install.resolve("linux_arm64"), name, "", "libtcvm.so");
                }
                case MACOS -> desktop(required, install.resolve("macos"), name, "", "libtcvm.dylib");
                case ANDROID -> {
                    required.add(install.resolve("android").resolve(name + ".aab"));
                    required.add(install.resolve("android").resolve(name + ".apk"));
                }
                case IOS -> required.add(install.resolve("ios").resolve(name + ".ipa"));
            }
        }
        return required;
    }

    private static void desktop(List<Path> files, Path dir, String name, String suffix, String vm) {
        files.add(dir.resolve(name + suffix));
        files.add(dir.resolve(name + ".tcz"));
        files.add(dir.resolve(vm));
    }

    // SDK 7.3.0 preserves the distribution timestamp when copying the VM.
    // Only that fixed runtime can be reused, never the application or its TCZ.
    private static boolean sameRuntime(Path path, DeployRequest request) {
        String file = path.getFileName().toString();
        if (!List.of("libtcvm.so", "libtcvm.dylib", "tcvm.dll").contains(file)) return false;
        Path source = request.sdkInstallation().resolve("dist/vm").resolve(path.getParent().getFileName()).resolve(file);
        try {
            return fingerprint(path) != null && Files.mismatch(path, source) == -1;
        } catch (IOException unavailable) { return false; }
    }

    private static Map<Path, String> snapshot(Path root) {
        Map<Path, String> result = new HashMap<>();
        for (Path path : files(root)) result.put(path, fingerprint(path));
        return result;
    }

    private static boolean changedSince(Path path, Map<Path, String> before) {
        Path absolute = path.toAbsolutePath();
        String current = fingerprint(absolute);
        return current != null && !current.equals(before.get(absolute));
    }

    private static String fingerprint(Path path) {
        try {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || attributes.size() == 0) return null;
            return attributes.fileKey() + ":" + attributes.size() + ":" + attributes.lastModifiedTime().toInstant();
        } catch (IOException ignored) { return null; }
    }

    private static List<Path> files(Path root) {
        if (!Files.isDirectory(root)) return new ArrayList<>();
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).map(Path::toAbsolutePath)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        } catch (IOException ignored) { return new ArrayList<>(); }
    }

    private static boolean isWindows() { return System.getProperty("os.name").startsWith("Windows"); }
}
