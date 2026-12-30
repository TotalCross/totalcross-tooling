/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */
package com.totalcross.gradle;

import com.totalcross.tooling.build.*;
import com.totalcross.tooling.sdk.SdkInspector;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.tasks.OutputFile;
import org.gradle.work.DisableCachingByDefault;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.file.RegularFileProperty;

@DisableCachingByDefault(because = "The model embeds absolute paths from the consuming project")
public abstract class ProjectModelTask extends DefaultTask {
    @Internal public abstract DirectoryProperty getProjectDirectory();
    @Internal public abstract DirectoryProperty getMainClasses();
    @Internal public abstract DirectoryProperty getTestClasses();
    @Internal public abstract DirectoryProperty getJdkPath();
    @Internal public abstract ConfigurableFileCollection getSourceRoots();
    @Internal public abstract ConfigurableFileCollection getTestSourceRoots();
    @Internal public abstract ConfigurableFileCollection getResourceRoots();
    @Classpath public abstract ConfigurableFileCollection getRuntimeClasspath();
    @Input public abstract Property<String> getSdkVersion();
    @Input public abstract Property<String> getApplicationClass();
    @Input public abstract Property<Integer> getJavaTarget();
    @Input public abstract ListProperty<String> getPlatforms();
    @Input public abstract ListProperty<String> getDeployArguments();
    @OutputFile public abstract RegularFileProperty getOutputFile();

    @TaskAction public void writeModel() throws IOException {
        Path project = getProjectDirectory().get().getAsFile().toPath();
        Path descriptor = getOutputFile().get().getAsFile().toPath();
        Path classes = getMainClasses().get().getAsFile().toPath();
        Path testClasses = getTestClasses().get().getAsFile().toPath();
        String mainClass = TotalCrossPreviewTask.discoverApplicationClass(classes, getApplicationClass().get());
        List<Path> dependencies = getRuntimeClasspath().getFiles().stream().map(java.io.File::toPath).toList();
        String hint = getSdkVersion().get();
        var sdk = SdkInspector.find(dependencies, hint.isBlank() ? null : hint);
        String sdkVersion = sdk.map(SdkInspector.Selection::version).orElse(hint);
        sdk.ifPresent(s -> getLogger().lifecycle("TotalCross model SDK {} from runtime {}", s.version(), s.jar().getFileName()));
        String jdk = getJdkPath().isPresent()
            ? "explicit:" + getJdkPath().get().getAsFile().toPath().toAbsolutePath().normalize() : "catalog:java-17";
        ProjectModel model = new ProjectModel(BuildTool.GRADLE, project,
            getSourceRoots().getFiles().stream().map(java.io.File::toPath).map(SourceRoot::new).toList(),
            getTestSourceRoots().getFiles().stream().map(java.io.File::toPath).map(SourceRoot::new).toList(),
            getResourceRoots().getFiles().stream().map(java.io.File::toPath).map(ResourceRoot::new).toList(),
            new ClassOutput(classes), new ClassOutput(testClasses), new DependencyClasspath(dependencies), mainClass, sdkVersion,
            sdkVersion.isBlank() ? "" : "com.totalcross:totalcross-sdk:" + sdkVersion, jdk,
            new JavaCompatibilityPolicy(Runtime.version().feature(), 17, getJavaTarget().get()), new RetrolambdaPlan(false, "modern default"),
            List.of(), getDeployArguments().get(), getPlatforms().get(),
            new PreviewSessionDescriptor(1, BuildTool.GRADLE, project, descriptor, mainClass, sdkVersion));
        Files.createDirectories(descriptor.getParent());
        Files.writeString(descriptor, new ProjectModelCodec().toJson(model));
        getLogger().lifecycle("TotalCross project model: {}", descriptor);
    }

}
