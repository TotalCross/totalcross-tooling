/*
 * Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
 * Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.totalcross;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import com.totalcross.tooling.deploy.DeployLogLevel;
import com.totalcross.tooling.deploy.DeployPlatform;
import com.totalcross.tooling.deploy.DeployRequest;
import com.totalcross.tooling.deploy.DeployResult;
import com.totalcross.tooling.deploy.DeployToolchain;
import com.totalcross.tooling.deploy.LegacyDeployService;
import com.totalcross.tooling.compatibility.JavaCompatibilityPolicy;
import com.totalcross.tooling.environment.*;
import com.totalcross.tooling.jdk.*;
import com.totalcross.tooling.platform.HostPlatform;
import com.totalcross.tooling.sdk.SdkDistributionResolver;
import com.totalcross.tooling.sdk.SdkInspector;
import com.totalcross.tooling.store.ExternalToolResolver;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

@Mojo(name = "package", requiresDependencyResolution = ResolutionScope.COMPILE_PLUS_RUNTIME)
public class TotalCrossMojo extends AbstractMojo {

    @Parameter
    private String name;

    @Parameter
    private String activationKey;

    @Parameter
    private String[] platforms;

    @Parameter
    private String[] externalResources;

    @Parameter
    private String certificates;

    @Parameter(property = "totalcross.totalcrossHome")
    private String totalcrossHome;

    @Parameter(property = "totalcross.home")
    private String homeOverride;

    @Parameter(property = "totalcross.sdkVersion")
    private String sdkVersion;

    @Parameter(property = "totalcross.sdkJar")
    private File sdkJar;

    @Parameter(property = "totalcross.deploySdkJar")
    private File deploySdkJar;

    @Parameter(defaultValue = "${session.offline}", readonly = true)
    private boolean offline;

    @Parameter(defaultValue = "${project.build.directory}", required = true)
    private String outputDirectory;

    @Parameter(defaultValue = "${project.build.finalName}", required = true)
    private String finalName;

    @Parameter(defaultValue = "${project.packaging}", required = true)
    private String packaging;

    @Parameter
    private boolean totalcrossLib;

    @Parameter(property = "totalcross.jdkPath")
    private String jdkPath;

    @Component
    private MavenProject mavenProject;

    private TCZUtils tczUtils;

    public void execute() throws MojoExecutionException, MojoFailureException {
        tczUtils = new TCZUtils(Path.of(outputDirectory), finalName + "." + packaging);
        tczUtils.setAdditionalFilePaths(externalResources);
        // Library identity follows the Maven artifact, even when the application name is set.
        String deployName = totalcrossLib ? TCZUtils.verifyAndFixLibName(mavenProject.getArtifactId())
                : (name == null || name.isBlank() ? mavenProject.getArtifactId() : name);
        try {
            deployThroughSharedService(deployName);
            if (totalcrossLib) {
                Path tcz = Paths.get(outputDirectory, deployName + ".tcz");
                tczUtils.addFileToJar(tcz.toString());
            }
        } catch (IOException e) {
            throw new MojoExecutionException("TotalCross packaging failed for " + deployName + ": " + e.getMessage(), e);
        }
    }

    private void addDependenciesToClasspath() throws IOException {
        getLog().info("┌───────── Adding Dependencies to classPath ──────────┐");
        int countTCDeps = 0;
        for (Artifact artifact : mavenProject.getArtifacts()) {
            String output = "│ " + artifact.getArtifactId() + "." + artifact.getType();
            if (tczUtils.extractTCZsFromArtifactDependency(artifact)) {
                output += " (TotalCross Library)";
                countTCDeps++;
            }
            getLog().info(output);
        }
        tczUtils.includeTCZLibsOnAllPKG();
        getLog().info("├─────────────────────────────────────────────────────");
        getLog().info("│ TotalCross Libraries: " + countTCDeps + " | Total: " + mavenProject.getArtifacts().size());
        getLog().info("└─────────────────────────────────────────────────────┘");

    }

    private List<Path> setupSDKPath(List<DeployPlatform> targets) throws IOException {
        try {
            SdkInspector.Selection sdk = MavenSdk.select(mavenProject, sdkVersion,
                    sdkJar == null ? null : sdkJar.toPath());
            int target = JavaCompatibilityPolicy.targetVersion(Paths.get(outputDirectory, finalName + "." + packaging));
            JavaCompatibilityPolicy.validate(sdk.version(), target);
            String configuredHome = homeOverride == null ? totalcrossHome : homeOverride;
            boolean explicit = configuredHome != null && !configuredHome.isBlank();
            getLog().info("TotalCross SDK " + sdk.version() + " from " + MavenSdk.origin(mavenProject, sdk)
                    + ", native resources from " + (explicit ? "totalcrossHome" : "managed distribution"));
            Path home = new SdkDistributionResolver(mavenCacheRoot()).resolve(sdk.version(),
                    explicit ? Paths.get(configuredHome) : null, offline);
            Path override = deploySdkJar == null ? null : deploySdkJar.toPath();
            var deployClasspath = new LinkedHashSet<>(SdkInspector.deployClasspath(sdk, home, override, explicit, targets));
            for (Artifact artifact : mavenProject.getArtifacts()) {
                if (artifact.getFile() == null || "pom".equals(artifact.getType())) continue;
                Path dependency = artifact.getFile().toPath();
                if (!Files.isSameFile(sdk.jar(), dependency)) deployClasspath.add(dependency);
            }
            if (override != null) getLog().info("Using explicit deploySdkJar for deployment only");
            String major = JavaCompatibilityPolicy.usesJdk11(sdk.version()) ? "11" : "17";
            JdkInstallation selectedJdk = JdkCatalogResolver.production(offline).resolve(
                    new JdkRequest(major, jdkPath == null ? null : Paths.get(jdkPath), null));
            ToolingEnvironment environment = new ToolingEnvironmentResolver(
                    new JdkSelector(new JdkCapabilityProbe(HostPlatform.detect()))).resolve(
                    new ToolingEnvironmentRequest(sdk.version(), home, explicit ? "totalcrossHome" : "managed",
                            target, new JdkRequest(major, selectedJdk.home(), null), List.of()));
            totalcrossHome = environment.sdkHome().toString();
            jdkPath = environment.toolingJdk().home().toString();
            return new ArrayList<>(deployClasspath);
        } catch (JdkSelectionException | IllegalArgumentException failure) {
            throw new IOException("TotalCross tooling environment is not usable: " + failure.getMessage(), failure);
        }
    }

    private Path mavenCacheRoot() {
        return Paths.get(System.getProperty("user.home"), ".totalcross", "sdk");
    }

    void deployThroughSharedService(String deployName) throws MojoExecutionException, IOException {
        List<DeployPlatform> targets = selectedPlatforms();
        List<Path> classpath = setupSDKPath(targets);
        addDependenciesToClasspath();
        List<String> options = new ArrayList<>();
        options.add("/p");
        options.add("/n"); options.add(deployName);
        if (activationKey != null && !activationKey.isBlank()) { options.add("/r"); options.add(activationKey); }
        if (certificates != null && !certificates.isBlank()) { options.add("/m"); options.add(certificates); }
        Path input = Paths.get(outputDirectory, finalName + "." + packaging).toAbsolutePath();
        Path source = totalcrossLib ? tczUtils.libraryInput(deployName) : input;
        try {
            classpath.add(source);
            DeployToolchain toolchain = new DeployToolchain(classpath);
            if (targets.contains(DeployPlatform.ANDROID)) {
                try {
                    ExternalToolResolver tools = new ExternalToolResolver(offline);
                    toolchain = toolchain.withAndroidTools(tools.resolve("protoc", Paths.get(jdkPath)),
                            tools.resolve("bundletool", Paths.get(jdkPath)));
                } catch (IOException unavailable) {
                    getLog().warn("Shared Android tools unavailable; selected SDK fallback will be checked: " + unavailable.getMessage());
                }
            }
            DeployRequest request = new DeployRequest(source, Paths.get(outputDirectory).toAbsolutePath(), Paths.get(totalcrossHome),
                    Paths.get(jdkPath), targets, totalcrossLib, DeployLogLevel.NORMAL, options);
            DeployResult result = new LegacyDeployService(toolchain).deploy(request);
            result.diagnostics().forEach(diagnostic -> getLog().info(diagnostic.message()));
            if (!result.succeeded()) throw new MojoExecutionException("Shared TotalCross deploy failed with exit " + result.exitCode());
        } finally {
            if (!source.equals(input)) java.nio.file.Files.deleteIfExists(source);
        }
    }

    private List<DeployPlatform> selectedPlatforms() throws MojoExecutionException {
        if (totalcrossLib || platforms == null) return List.of();
        List<DeployPlatform> result = new ArrayList<>();
        for (String value : platforms) {
            String normalized = value.replaceFirst("^-", "").replace('-', '_').toUpperCase(Locale.ROOT);
            try { result.add(DeployPlatform.valueOf(normalized)); }
            catch (IllegalArgumentException error) { throw new MojoExecutionException("Unsupported TotalCross platform: " + value, error); }
        }
        return result;
    }
}
