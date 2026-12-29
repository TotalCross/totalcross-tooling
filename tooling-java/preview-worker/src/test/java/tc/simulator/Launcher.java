// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package tc.simulator;

import tc.preview.PreviewFrame;
import tc.preview.PreviewFrameSink;
import totalcross.ui.Container;
import totalcross.ui.Control;
import totalcross.ui.MainWindow;

public final class Launcher {
  public static Launcher last;
  public static boolean failShow;
  public static Runnable onPresent;
  public String action = "";
  public boolean prepared;
  public int pumpCount;
  private final PreviewFrameSink sink;
  private final EventLoop eventLoop = new EventLoop();

  public Launcher(PreviewFrameSink sink) {
    this.sink = sink;
    last = this;
    present();
  }

  public void preparePreviewMainWindowReload() { prepared = true; }
  public void replaceMainWindow(MainWindow mainWindow, String args) { action = "main-window"; present(); }
  public void showContainer(Container container) {
    action = "container";
    if (failShow) throw new IllegalStateException("public show failure");
    present();
  }
  public void showControl(Control control) { action = "control"; present(); }
  public void pumpEvents() { pumpCount++; }
  public void updateScreen() { present(); }

  public static final class EventLoop {
    private int polls;
    public boolean invoke(Runnable task, long timeoutMillis) {
      if (++polls == 2) MainWindow.completeStartup();
      task.run();
      return true;
    }
  }

  private void present() {
    if (onPresent != null) onPresent.run();
    sink.present(new PreviewFrame());
  }
}
