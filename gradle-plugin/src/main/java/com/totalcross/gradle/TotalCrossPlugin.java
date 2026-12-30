/*
 * Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.totalcross.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.GradleException;
import org.gradle.api.JavaVersion;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.ProjectDependency;
import org.gradle.api.artifacts.component.ModuleComponentIdentifier;
import org.gradle.api.artifacts.result.ResolvedComponentResult;
import org.gradle.api.artifacts.result.ResolvedDependencyResult;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.compile.JavaCompile;
import java.io.File;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.attributes.java.TargetJvmVersion;
import org.gradle.api.tasks.bundling.Jar;

/** Registers the TotalCross application packaging task on Java projects. */
public class TotalCrossPlugin implements Plugin<Project> {
    @Override
    public void apply(Project project) {
        requireJava17(JavaVersion.current());
        boolean library = isLibraryPlugin();
        project.getPluginManager().apply(JavaPlugin.class);
        TotalCrossExtension extension = new TotalCrossExtension(project, project.getObjects());
        project.getExtensions().add("totalcross", extension);
        extension.getApplicationName().convention(project.getName());
        extension.getTotalcrossLib().convention(library);
        var providers = project.getProviders();
        var layout = project.getLayout();
        var build = layout.getBuildDirectory();
        var offline = project.getGradle().getStartParameter().isOffline();
        var home = providers.gradleProperty("totalcross.home").orElse(providers.gradleProperty("totalcross.totalcrossHome"));
        var projectDir = layout.getProjectDirectory();
        extension.getTotalcrossHome().convention(home.map(projectDir::dir));
        extension.getJdkPath().convention(providers.gradleProperty("totalcross.jdkPath").map(projectDir::dir));
        extension.getDeploySdkJar().convention(providers.gradleProperty("totalcross.deploySdkJar").map(projectDir::file));
        extension.getSdkVersion().convention(providers.gradleProperty("totalcross.sdkVersion"));
        var sdkOverride = providers.gradleProperty("totalcross.sdkJar");
        if (sdkOverride.isPresent()) {
            // Exclude the module before resolution, including transitive references.
            project.getConfigurations().configureEach(c -> {
                if (c.isCanBeResolved()) c.exclude(Map.of("group", "com.totalcross", "module", "totalcross-sdk"));
            });
            project.getDependencies().add("implementation", project.files(sdkOverride.get()));
            var helpers = extension.getTotalcrossHome().map(dir -> dir.dir("dist/libs").getAsFileTree()
                    .matching(spec -> spec.include("*.jar").exclude("totalcross-runtime-java*.jar", "totalcross-sdk*.jar")));
            project.getDependencies().add("runtimeOnly", project.files(helpers.orElse(project.files().getAsFileTree())));
        }

        // The compiler runs on the Java 17 toolchain while the application
        // bytecode target is independently constrained by the SDK policy.
        // Keep dependency variant selection on the compiler JVM instead of
        // letting JavaCompile.options.release (for example, 8) reject the
        // Java-17 aggregate SDK before the packaging policy can run.
        project.getConfigurations().named("compileClasspath").configure(configuration ->
                configuration.getAttributes().attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17));
        Configuration runtimeClasspath = project.getConfigurations().getByName("runtimeClasspath");
        runtimeClasspath.getAttributes().attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17);
        Configuration retrolambda = project.getConfigurations().maybeCreate("totalcrossRetrolambda");
        retrolambda.setCanBeConsumed(false);
        retrolambda.setCanBeResolved(true);
        var jar = project.getTasks().named("jar", Jar.class);
        var sdkHint = runtimeClasspath.getIncoming().getResolutionResult().getRootComponent()
                .map(TotalCrossPlugin::sdkHint);
        var sdkVersion = extension.getSdkVersion().orElse(sdkHint);
        // The configuration cache snapshots even internal file collections. A modern
        // offline build must not require the legacy transformer in the local cache.
        var transformer = project.getDependencies().create("net.orfjackal.retrolambda:retrolambda:2.5.7");
        retrolambda.getDependencies().addAllLater(sdkVersion.map(version ->
                !version.isBlank() && JavaTargetCompatibility.usesJdk11(version)
                        ? List.of(transformer) : List.of()));
        File sdkCache = new File(project.getGradle().getGradleUserHomeDir(), "caches/totalcross/sdk");
        var packageTask = project.getTasks().register("totalcrossPackage", TotalCrossPackageTask.class, task -> {
            task.setGroup("build");
            task.setDescription(library ? "Packages the library with tc.Deploy." : "Packages the application with tc.Deploy.");
            task.dependsOn(jar);
            // Java's jar task can restore a plain archive on the next build.
            // Only packaging needs the enriched JAR from sibling libraries.
            task.getOutputs().upToDateWhen(t -> !((TotalCrossPackageTask) t).getTotalcrossLib().get());
            task.getSdkCache().fileValue(sdkCache);
            task.getOffline().set(offline);
            task.getApplicationJar().set(jar.flatMap(Jar::getArchiveFile));
            task.getRuntimeClasspath().from(runtimeClasspath);
            task.getRetrolambdaClasspath().from(retrolambda);
            task.getApplicationName().convention(extension.getApplicationName());
            task.getSdkVersion().convention(sdkVersion);
            task.getPlatforms().convention(extension.getPlatforms());
            task.getActivationKey().convention(extension.getActivationKey());
            task.getTotalcrossHome().convention(extension.getTotalcrossHome());
            task.getDeploySdkJar().convention(extension.getDeploySdkJar());
            task.getJdkPath().convention(extension.getJdkPath());
            task.getTotalcrossLib().convention(extension.getTotalcrossLib());
            task.getLogLevel().convention(extension.getLogLevel());
            task.getCertificates().convention(extension.getCertificates());
            task.getDeployArguments().convention(extension.getDeployArguments());
            task.getExternalResources().from(extension.getExternalResources());
            task.getOutputDirectory().convention(build.dir("totalcross"));
        });
        // Only package consumers need sibling TCZs. Inspect declarations after all
        // projects have configured the DSL, without resolving runtimeClasspath.
        project.getGradle().projectsEvaluated(gradle -> {
            for (ProjectDependency dependency : runtimeClasspath.getAllDependencies().withType(ProjectDependency.class)) {
                Project producer = project.project(dependency.getPath());
                if (producer == project) continue;
                var producerExtension = producer.getExtensions().findByType(TotalCrossExtension.class);
                if (producerExtension != null && producerExtension.getTotalcrossLib().get()) {
                    var producerTask = producer.getTasks().named("totalcrossPackage");
                    packageTask.configure(task -> task.dependsOn(producerTask));
                }
            }
        });
        project.getTasks().named("assemble").configure(task -> task.dependsOn(packageTask));
        var modelTask = project.getTasks().register("totalcrossProjectModel", ProjectModelTask.class);
        var sources = project.getExtensions().getByType(SourceSetContainer.class);
        var main = sources.getByName("main");
        var test = sources.getByName("test");
        var mainCompile = project.getTasks().named(main.getCompileJavaTaskName(), JavaCompile.class);
        var testCompile = project.getTasks().named(test.getCompileJavaTaskName(), JavaCompile.class);
        var classes = mainCompile.flatMap(JavaCompile::getDestinationDirectory);
        modelTask.configure(task -> {
            // Project dependencies can compile against classes but run from JARs.
            task.dependsOn("classes", runtimeClasspath);
            task.getOutputs().upToDateWhen(ignored -> false);
            task.getProjectDirectory().set(layout.getProjectDirectory());
            task.getOutputFile().convention(build.file("totalcross/project-model.json"));
            task.getMainClasses().set(classes);
            task.getTestClasses().set(testCompile.flatMap(JavaCompile::getDestinationDirectory));
            task.getApplicationClass().convention(extension.getApplicationName());
            task.getRuntimeClasspath().from(main.getRuntimeClasspath());
            task.getSourceRoots().from(main.getAllJava().getSourceDirectories());
            task.getTestSourceRoots().from(test.getAllJava().getSourceDirectories());
            task.getResourceRoots().from(main.getResources().getSourceDirectories());
            task.getSdkVersion().convention(sdkVersion);
            task.getJdkPath().convention(extension.getJdkPath());
            task.getJavaTarget().set(mainCompile.flatMap(c -> c.getOptions().getRelease().orElse(
                    Integer.parseInt(JavaVersion.toVersion(c.getTargetCompatibility()).getMajorVersion()))));
            task.getDeployArguments().convention(extension.getDeployArguments());
            task.getPlatforms().convention(extension.getPlatforms());
        });
        project.getTasks().withType(TotalCrossPreviewTask.class).configureEach(task -> {
            task.dependsOn(modelTask);
            task.getProjectDirectory().set(layout.getProjectDirectory());
            task.getMainClasses().set(classes);
            task.getSessionFile().convention(build.file("totalcross/preview-session.json"));
            task.getWatchedInputs().from(project.fileTree("src/main"));
            task.getNoLaunch().set(providers.gradleProperty("totalcross-preview.noLaunch").map(Boolean::parseBoolean).orElse(false));
            task.getOffline().set(offline);
            task.getApplicationClass().convention(extension.getApplicationName());
            task.getJdkPath().convention(extension.getJdkPath());
        });
        project.getTasks().register("totalcrossPreview", TotalCrossPreviewTask.class);
        project.getTasks().register("totalcrossRun", TotalCrossPreviewTask.class, task -> {
            task.getPresentationMode().set("run");
        });
        project.getTasks().register("totalcrossPreviewStop", TotalCrossPreviewStopTask.class,
                task -> task.getSessionFile().convention(build.file("totalcross/preview-session.json")));
        project.getTasks().register("totalcrossConvertProject", TotalCrossConvertProjectTask.class, task -> {
            task.setGroup("totalcross");
            task.getOffline().set(offline);
            task.getProjectDirectory().convention(layout.getProjectDirectory());
            task.getPlanFile().convention(build.file("totalcross/conversion-plan.json"));
            task.setDescription("Analyzes or converts this project through the shared TotalCross conversion engine.");
        });
    }

    protected boolean isLibraryPlugin() {
        return false;
    }

    // Resolution metadata is available before sibling JARs have been produced.
    // Querying a resolved artifact provider here would break cache serialization.
    private static String sdkHint(ResolvedComponentResult root) {
        var queue = new ArrayDeque<ResolvedComponentResult>();
        var seen = new HashSet<ResolvedComponentResult>();
        queue.add(root);
        while (!queue.isEmpty()) {
            var component = queue.remove();
            if (!seen.add(component)) continue;
            if (component.getId() instanceof ModuleComponentIdentifier id
                    && "com.totalcross".equals(id.getGroup()) && "totalcross-sdk".equals(id.getModule())) {
                return id.getVersion();
            }
            for (var dependency : component.getDependencies()) {
                if (dependency instanceof ResolvedDependencyResult resolved && !resolved.isConstraint()) {
                    queue.add(resolved.getSelected());
                }
            }
        }
        return "";
    }

    static void requireJava17(JavaVersion runtime) {
        if (!runtime.isCompatibleWith(JavaVersion.toVersion(17))) {
            throw new GradleException("TotalCross Gradle plugins require Java 17 or newer to load; "
                    + "run Gradle with a Java 17 runtime. Application bytecode targets remain independent.");
        }
    }
}
