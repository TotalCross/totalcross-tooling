// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package tc.preview;

public final class PreviewBootstrap {
  public static final class FutureSession extends tc.preview.internal.SimulatorPreviewSession {
    public static String called;
    public FutureSession(PreviewFrameSink sink) { super(sink); }
    public void show(String name) {
      called = name;
      if (name.contains("Container")) throw new IllegalArgumentException("rejected");
    }
  }

  private PreviewBootstrap() { }

  public static Object start(String mainClass, String[] args, ClassLoader loader, PreviewFrameSink sink) {
    new previewfixture.PreviewMainWindow();
    if (args.length > 0 && args[0].equals("future")) return new FutureSession(sink);
    return new tc.preview.internal.SimulatorPreviewSession(sink);
  }
}
