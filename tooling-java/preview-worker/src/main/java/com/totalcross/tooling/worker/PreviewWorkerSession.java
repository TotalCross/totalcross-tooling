// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import com.totalcross.tooling.protocol.*;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Authenticated command loop owned by the disposable worker process. */
public final class PreviewWorkerSession implements AutoCloseable {
  private final Socket socket;
  private final String token;
  private final WorkerRuntime runtime;
  private final DataInputStream input;
  private final DataOutputStream output;
  private final Object frameMonitor = new Object();
  private long frameCount;
  private volatile long activeRequestId;
  private boolean largeFrames;
  private Thread controlThread;
  private record Visual(long revision, FrameData frame) { }
  private final java.util.concurrent.ArrayBlockingQueue<Visual> visuals =
      new java.util.concurrent.ArrayBlockingQueue<>(1);
  private volatile boolean transitioning;
  private volatile boolean closed;
  private final ProtocolCodec.FrameWriter frameWriter = new ProtocolCodec.FrameWriter();
  private volatile String expectedFailureClass = "";

  public PreviewWorkerSession(Socket socket, String token, WorkerRuntime runtime) throws IOException {
    this.socket = socket;
    this.token = token;
    this.runtime = runtime;
    this.input = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
    this.output = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
  }

  public void run() throws IOException {
    ProtocolMessage hello = SessionAuthenticator.authenticate(input, token);
    largeFrames = ProtocolCodec.LARGE_FRAMES.equals(text(hello));
    send(MessageType.READY, 0, "authenticated".getBytes(StandardCharsets.UTF_8));
    controlThread = Thread.currentThread();
    Thread sender = new Thread(this::streamFrames, "totalcross-preview-frames");
    sender.setDaemon(true);
    sender.start();
    try (var signal = new SdkEventLoopFailureSignal(this::onSdkEventLoopFailure)) {
      ProtocolMessage message;
      while ((message = ProtocolCodec.read(input, largeFrames)) != null) {
        dispatch(message);
        if (message.type() == MessageType.STOP) break;
      }
    } finally {
      closed = true;
      sender.interrupt();
      runtime.close();
      send(MessageType.CLOSED, 0, new byte[0]);
    }
  }

  private void dispatch(ProtocolMessage message) throws IOException {
    try {
      switch (message.type()) {
        case START -> {
          String[] values = text(message).split("\\n", -1);
          beginGeneration(message);
          expectedFailureClass = values[0];
          send(MessageType.READY, message.requestId(), new byte[0]);
          runtime.start(values[0], java.util.Arrays.copyOfRange(values, 1, values.length), this::sendFrame);
        }
        case RESIZE -> {
          String[] values = text(message).split(",");
          runtime.resize(Integer.parseInt(values[0]), Integer.parseInt(values[1]), Double.parseDouble(values[2]));
        }
        case POINTER -> {
          String[] values = text(message).split(",");
          runtime.pointer(Integer.parseInt(values[0]), Integer.parseInt(values[1]), Integer.parseInt(values[2]),
              Boolean.parseBoolean(values[3]));
        }
        case KEY -> {
          String[] values = text(message).split(",");
          runtime.key(Integer.parseInt(values[0]), Boolean.parseBoolean(values[1]), Integer.parseInt(values[2]));
        }
        case SHOW -> {
          long previousFrames = frameCount();
          beginGeneration(message);
          expectedFailureClass = text(message);
          runtime.show(text(message));
          awaitFrameAfter(previousFrames, "selected component");
          send(MessageType.SHOW_READY, message.requestId(), new byte[0]);
        }
        case RELOAD -> {
          String value = text(message);
          long previousFrames = frameCount();
          beginGeneration(message);
          runtime.close();
          String[] values = value.split("\\n", -1);
          expectedFailureClass = values[0];
          runtime.start(values[0], java.util.Arrays.copyOfRange(values, 1, values.length), this::sendFrame);
          awaitFrameAfter(previousFrames, "reload");
          send(MessageType.RELOAD_READY, message.requestId(), new byte[0]);
        }
        case STOP -> { }
        default -> throw new ProtocolException("unsupported worker command: " + message.type());
      }
      transitioning = false;
    } catch (Throwable e) {
      String detail = e.getMessage() == null ? e.getClass().getName() : e.getMessage();
      send(MessageType.ERROR, message.requestId(), detail.getBytes(StandardCharsets.UTF_8));
      // Keep the incumbent session available after a rejected selection.
      if (message.type() == MessageType.SHOW && (e instanceof RuntimeException || e instanceof LinkageError)) return;
      if (e instanceof Error error) throw error;
      throw new IOException("preview worker command failed", e);
    } finally {
      expectedFailureClass = "";
    }
  }

  private void beginGeneration(ProtocolMessage message) {
    transitioning = true;
    visuals.clear();
    activeRequestId = message.requestId();
  }

  // Never perform socket IO on the SDK event loop. Command frames are reliable
  // and written before the corresponding acknowledgement. Animations coalesce.
  private void streamFrames() {
    try {
      while (!closed) {
        Visual visual = visuals.take();
        synchronized (output) {
          if (closed || transitioning || visual.revision() != activeRequestId) continue;
          frameWriter.write(output, largeFrames ? visual.revision() : 0, token, visual.frame(), largeFrames);
        }
      }
    } catch (InterruptedException stopped) {
      Thread.currentThread().interrupt();
    } catch (IOException failure) {
      try { socket.close(); } catch (IOException ignored) { }
    }
  }

  private void sendFrame(FrameData frame) {
    if (Thread.currentThread() != controlThread) {
      long revision = activeRequestId;
      if (closed || transitioning) return;
      Visual visual = new Visual(revision, frame);
      if (!visuals.offer(visual)) {
        visuals.poll();
        visuals.offer(visual);
      }
      return;
    }
    try {
      synchronized (output) { frameWriter.write(output, largeFrames ? activeRequestId : 0, token, frame, largeFrames); }
      synchronized (frameMonitor) {
        frameCount++;
        frameMonitor.notifyAll();
      }
    } catch (IOException e) { throw new UncheckedIOException(e); }
  }

  private void onSdkEventLoopFailure(Throwable failure) {
    String expected = expectedFailureClass;
    if (expected.isEmpty() || !mentionsClass(failure, expected)) return;
    runtime.eventLoopFailure(failure);
  }

  private static boolean mentionsClass(Throwable failure, String className) {
    String prefix = className + "$";
    for (StackTraceElement frame : failure.getStackTrace()) {
      if (frame.getClassName().equals(className) || frame.getClassName().startsWith(prefix)) return true;
    }
    return false;
  }

  private long frameCount() {
    synchronized (frameMonitor) { return frameCount; }
  }

  private void awaitFrameAfter(long previousFrames, String operation) throws IOException {
    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(15);
    synchronized (frameMonitor) {
      while (frameCount <= previousFrames) {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) throw new IOException("preview " + operation + " did not produce a first frame");
        try {
          java.util.concurrent.TimeUnit.NANOSECONDS.timedWait(frameMonitor, remaining);
        } catch (InterruptedException interrupted) {
          Thread.currentThread().interrupt();
          throw new IOException("preview " + operation + " was interrupted", interrupted);
        }
      }
    }
  }

  private void send(MessageType type, long requestId, byte[] payload) throws IOException {
    synchronized (output) { ProtocolCodec.write(output, new ProtocolMessage(type, requestId, token, payload)); }
  }

  private static String text(ProtocolMessage message) { return new String(message.payload(), StandardCharsets.UTF_8); }

  @Override public void close() throws IOException { socket.close(); }
}
