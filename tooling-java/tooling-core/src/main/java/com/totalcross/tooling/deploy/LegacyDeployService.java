// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0

package com.totalcross.tooling.deploy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
        List<Path> before = files(request.outputDirectory());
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

    private static DeployResult result(int code, List<Path> before, DeployRequest request,
                                       List<DeployDiagnostic> diagnostics) {
        List<Path> after = files(request.outputDirectory());
        after.removeAll(before);
        return new DeployResult(code, after, diagnostics);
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
