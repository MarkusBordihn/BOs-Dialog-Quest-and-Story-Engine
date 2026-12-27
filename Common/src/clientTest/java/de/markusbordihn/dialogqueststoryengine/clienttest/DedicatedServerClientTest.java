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

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

@EnabledIfSystemProperty(named = DedicatedTestServer.ENABLED_PROPERTY, matches = "true")
@Timeout(value = 8, unit = TimeUnit.MINUTES)
class DedicatedServerClientTest extends EditorClientTestBase {

  private static final String LEARN_SECRET_CHOICE = "[fact] Tell me a secret";
  private static final String SECRET_ROOM_CHOICE = "[gated] Ask about the secret room";
  private static final String PERSISTED_FACT = "dqse_test.server_restart";

  private static DedicatedTestServer server;
  private static String playerName;

  private static void enterServerAsOperator() {
    client.joinServer(server.address());
    server.run("op " + playerName);
    client.await(Until.chunksRendered());
  }

  private static void placeTargetBlockOnServer() {
    server.run(
        "fill %d %d -3 %d %d 6 minecraft:smooth_stone"
            .formatted(PLATFORM_X - 3, PLATFORM_Y, PLATFORM_X + 3, PLATFORM_Y));
    server.run(
        "setblock %d %d %d minecraft:gold_block".formatted(PLATFORM_X, STANDING_Y, TARGET_Z));
    server.run("tp %s %d.5 %d 0.5 0 0".formatted(playerName, PLATFORM_X, STANDING_Y));
    client.await(Until.chunksRendered());
  }

  private static void holdOnServer(String item) {
    server.run("item replace entity " + playerName + " weapon.mainhand with " + item);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
  }

  private static void assertPersistedFact() {
    String feedback =
        server.run("execute as " + playerName + " run dqse fact get " + PERSISTED_FACT);
    assertTrue(feedback.contains("kept"), feedback);
  }

  @AfterAll
  static void stopServer() {
    if (server == null) {
      return;
    }

    try {
      client.leaveWorld();
    } finally {
      server.close();
    }
  }

  @BeforeEach
  void joinDedicatedServer() throws IOException {
    if (server == null) {
      playerName = client.state().profileGet().profile().orElseThrow().name();
      server = DedicatedTestServer.startWithNewWorld();
    }
    if (!client.onMultiplayerServer()) {
      enterServerAsOperator();
    }
  }

  @Test
  @DisplayName("Dialog choices and facts work over the network of a dedicated server")
  void dialogRunsOnTheDedicatedServer() {
    client.runCommand(
        "dqse dialog open dqse_test:guide",
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text(LEARN_SECRET_CHOICE)));
    client.assertState(Until.not(Until.widgetPresent(By.text(SECRET_ROOM_CHOICE))));

    clickDialogChoice(LEARN_SECRET_CHOICE);

    client.await(Until.widgetPresent(By.text(SECRET_ROOM_CHOICE)));
    client.saveScreenshot("dedicated_server_dialog");
  }

  @Test
  @DisplayName("The editor lists the content of the dedicated server")
  void editorListsServerContent() {
    client.runCommand(
        "dqse interactions", Until.widgetPresent(By.text("Interaction Overview")));
    client.clickAndAwait(HOME_BUTTON, Until.widgetPresent(By.text("Dialogs")));
    client.clickAndAwait(By.text("Dialogs"), Until.widgetPresent(By.text("dqse_test:guide")));
    client.clickAndAwait(By.text("Home"), Until.widgetPresent(By.text("Quests")));
    client.clickAndAwait(
        By.text("Quests"), Until.widgetPresent(By.text("dqse_test:overview_quest")));
    client.saveScreenshot("dedicated_server_quests");
  }

  @Test
  @DisplayName("A quest started on the dedicated server completes with a real pickup")
  void questCompletesOnTheDedicatedServer() {
    awaitChatLine(
        () -> client.runCommand("dqse quest start dqse_test:overview_quest"),
        "Quest started: dqse_test:overview_quest");
    awaitChatLine(
        () ->
            server.run(
                "execute at "
                    + playerName
                    + " run summon minecraft:item ~ ~ ~"
                    + " {Item:{id:\"minecraft:nether_star\",Count:1b},PickupDelay:0s}"),
        "Quest complete: dqse_test:overview_quest");
  }

  @Test
  @DisplayName("Wand interactions and facts survive a restart of the dedicated server")
  void interactionsAndFactsSurviveARestart() throws IOException {
    placeTargetBlockOnServer();
    holdOnServer(INTERACTION_WAND);
    openInteractionEditor();
    openActionEditor();
    fillAction("Open Dialog", "dqse_test:guide", null);
    addActionAndAwaitSummary("Open Dialog: dqse_test:guide");
    saveInteraction();
    closeEditor();
    server.run("execute as " + playerName + " run dqse fact set " + PERSISTED_FACT + " kept");
    assertPersistedFact();

    client.leaveWorld();
    server.stop();
    server.start();
    enterServerAsOperator();

    assertPersistedFact();
    holdOnServer("minecraft:air");
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS), Until.widgetPresent(By.text("Goodbye")));
  }

  @Test
  @DisplayName("Without operator rights neither the wand nor the commands open the editor")
  void editorNeedsOperatorRights() {
    placeTargetBlockOnServer();
    holdOnServer(INTERACTION_WAND);
    server.run("deop " + playerName);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));

    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.assertState(Until.noScreen());
    client.runCommand("dqse interactions");
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.assertState(Until.noScreen());
  }

  @AfterEach
  void closeScreensAndRestoreOperatorRights() {
    if (client.isScreenInstanceOf(DIALOG_SCREEN_CLASS)) {
      client.pressKey("escape");
    }
    closeEditor();
    server.run("op " + playerName);
    server.run("dqse clear confirm");
  }

  @Override
  void removeTargetAndInteractions() {}

  @Override
  void closeStoryScreenAndLeaveTestMode() {}
}
