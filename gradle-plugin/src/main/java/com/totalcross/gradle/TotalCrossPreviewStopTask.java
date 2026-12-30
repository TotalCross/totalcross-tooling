/* Copyright (C) 2026 Amalgam Solucoes em TI Ltda. */
/* SPDX-License-Identifier: Apache-2.0 */
package com.totalcross.gradle;

import com.totalcross.tooling.preview.PreviewProcessTerminator;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

@DisableCachingByDefault(because = "Stopping a preview changes an external process")
public abstract class TotalCrossPreviewStopTask extends DefaultTask {
    @Internal public abstract RegularFileProperty getSessionFile();
    @TaskAction public void stopPreview() throws java.io.IOException {
        var file = getSessionFile().get().getAsFile().toPath();
        if (PreviewProcessTerminator.stop(file)) getLogger().lifecycle("TotalCross preview session stopped");
    }
}
