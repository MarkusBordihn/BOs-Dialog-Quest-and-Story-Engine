/*
 * Copyright 2025 Markus Bordihn
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
 * associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute,
 * sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all copies or
 * substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
 * NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
 * DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package de.markusbordihn.dialogqueststoryengine.clienttest;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

final class DedicatedTestServer implements AutoCloseable {

  static final String ENABLED_PROPERTY = "dqse.dedicatedServerTest";

  private static final String LOOPBACK_ADDRESS = "127.0.0.1";
  private static final String CLIENT_RUN_TASK = "runClientTest";
  private static final String SERVER_RUN_TASK = "runServerTest";
  private static final Duration START_TIMEOUT = Duration.ofMinutes(4);
  private static final Duration STOP_TIMEOUT = Duration.ofSeconds(60);
  private static final Duration CONNECT_INTERVAL = Duration.ofMillis(500);
  private static final int READ_TIMEOUT_MILLISECONDS = 30_000;
  private static final int REMOTE_CONSOLE_LOGIN = 3;
  private static final int REMOTE_CONSOLE_COMMAND = 2;
  private static final int REMOTE_CONSOLE_REQUEST_ID = 1;

  private final Path serverDirectory;
  private final Path logFile;
  private final String remoteConsolePassword = UUID.randomUUID().toString();
  private final int serverPort;
  private final int remoteConsolePort;
  private Process process;
  private Socket remoteConsole;

  private DedicatedTestServer(Path serverDirectory) throws IOException {
    this.serverDirectory = serverDirectory;
    this.logFile = serverDirectory.resolve("launch.log");
    this.serverPort = freeLoopbackPort();
    this.remoteConsolePort = freeLoopbackPort();
  }

  static boolean isTestRun() {
    return Boolean.getBoolean(ENABLED_PROPERTY);
  }

  static DedicatedTestServer startWithNewWorld() throws IOException {
    Path gameDirectory = Path.of(System.getProperty("clientruntime.gameDirectory"));
    Path serverDirectory = gameDirectory.resolveSibling("servertest");
    Files.createDirectories(serverDirectory);
    deleteDirectory(serverDirectory.resolve("world"));
    DedicatedTestServer server = new DedicatedTestServer(serverDirectory);
    server.start();
    return server;
  }

  private static void deleteDirectory(Path directory) throws IOException {
    if (!Files.exists(directory)) {
      return;
    }

    try (Stream<Path> paths = Files.walk(directory)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }

  private static int freeLoopbackPort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
      return socket.getLocalPort();
    }
  }

  String address() {
    return LOOPBACK_ADDRESS + ":" + this.serverPort;
  }

  void start() throws IOException {
    Files.writeString(this.serverDirectory.resolve("eula.txt"), "eula=true\n");
    this.writeServerProperties();

    boolean windows =
        System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    Path projectDirectory = Path.of(System.getProperty("clientruntime.projectDirectory"));
    String serverRunTask =
        System.getProperty("clientruntime.runTask").replace(CLIENT_RUN_TASK, SERVER_RUN_TASK);
    this.process =
        new ProcessBuilder(
                projectDirectory.resolve(windows ? "gradlew.bat" : "gradlew").toString(),
                "--console=plain",
                serverRunTask)
            .directory(projectDirectory.toFile())
            .redirectErrorStream(true)
            .redirectOutput(this.logFile.toFile())
            .start();
    try {
      this.connectRemoteConsole();
    } catch (RuntimeException e) {
      this.stopProcessTree();
      throw e;
    }
  }

  void stop() {
    try {
      this.run("stop");
      this.remoteConsole.close();
      if (!this.process.waitFor(STOP_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
        throw new IllegalStateException("The server did not stop, see " + this.logFile);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while stopping the server.", e);
    }
  }

  String run(String command) {
    try {
      return this.request(REMOTE_CONSOLE_COMMAND, command);
    } catch (IOException e) {
      throw new UncheckedIOException("The server did not answer '" + command + "'.", e);
    }
  }

  private void writeServerProperties() throws IOException {
    Properties properties = new Properties();
    properties.setProperty("server-ip", LOOPBACK_ADDRESS);
    properties.setProperty("server-port", Integer.toString(this.serverPort));
    properties.setProperty("enable-rcon", "true");
    properties.setProperty("rcon.port", Integer.toString(this.remoteConsolePort));
    properties.setProperty("rcon.password", this.remoteConsolePassword);
    properties.setProperty("online-mode", "false");
    properties.setProperty("enforce-secure-profile", "false");
    properties.setProperty("level-type", "minecraft:flat");
    properties.setProperty("generate-structures", "false");
    properties.setProperty("gamemode", "creative");
    properties.setProperty("difficulty", "peaceful");
    properties.setProperty("spawn-monsters", "false");
    properties.setProperty("spawn-animals", "false");
    properties.setProperty("spawn-npcs", "false");
    properties.setProperty("spawn-protection", "0");
    properties.setProperty("view-distance", "6");
    try (OutputStream stream =
        Files.newOutputStream(this.serverDirectory.resolve("server.properties"))) {
      properties.store(stream, null);
    }
  }

  private void connectRemoteConsole() {
    Instant deadline = Instant.now().plus(START_TIMEOUT);
    while (Instant.now().isBefore(deadline)) {
      if (!this.process.isAlive()) {
        throw new IllegalStateException("The server did not start, see " + this.logFile);
      }

      try {
        this.remoteConsole = this.openRemoteConsole();
        this.logInToRemoteConsole();
        return;
      } catch (IOException e) {
        this.waitForNextAttempt();
      }
    }

    throw new IllegalStateException(
        "The server was not ready within " + START_TIMEOUT + ", see " + this.logFile);
  }

  private void logInToRemoteConsole() throws IOException {
    try {
      this.remoteConsole.setSoTimeout(READ_TIMEOUT_MILLISECONDS);
      this.request(REMOTE_CONSOLE_LOGIN, this.remoteConsolePassword);
    } catch (IOException e) {
      this.remoteConsole.close();
      throw e;
    }
  }

  private Socket openRemoteConsole() throws IOException {
    Socket socket = new Socket(InetAddress.getLoopbackAddress(), this.remoteConsolePort);
    boolean connectedToItself = socket.getLocalPort() == this.remoteConsolePort;
    if (connectedToItself) {
      socket.close();
      throw new ConnectException(
          "The remote console socket connected to itself and would only echo requests.");
    }

    return socket;
  }

  private void waitForNextAttempt() {
    try {
      Thread.sleep(CONNECT_INTERVAL.toMillis());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while waiting for the server.", e);
    }
  }

  private String request(int type, String payload) throws IOException {
    byte[] content = payload.getBytes(StandardCharsets.UTF_8);
    int length = Integer.BYTES * 2 + content.length + 2;
    ByteBuffer packet =
        ByteBuffer.allocate(Integer.BYTES + length).order(ByteOrder.LITTLE_ENDIAN);
    packet.putInt(length).putInt(REMOTE_CONSOLE_REQUEST_ID).putInt(type).put(content);
    this.remoteConsole.getOutputStream().write(packet.array());
    this.remoteConsole.getOutputStream().flush();

    DataInputStream input = new DataInputStream(this.remoteConsole.getInputStream());
    byte[] answer = new byte[Integer.reverseBytes(input.readInt())];
    input.readFully(answer);
    int requestId = ByteBuffer.wrap(answer).order(ByteOrder.LITTLE_ENDIAN).getInt();
    if (requestId != REMOTE_CONSOLE_REQUEST_ID) {
      throw new IllegalStateException("The server refused the remote console login.");
    }

    int contentOffset = Integer.BYTES * 2;
    return new String(
        answer, contentOffset, answer.length - contentOffset - 2, StandardCharsets.UTF_8);
  }

  private void stopProcessTree() {
    this.process.descendants().forEach(ProcessHandle::destroyForcibly);
    this.process.destroyForcibly();
  }

  @Override
  public void close() {
    if (!this.process.isAlive()) {
      return;
    }

    try {
      this.stop();
    } finally {
      this.stopProcessTree();
    }
  }
}
