/*
 * Copyright 2026 Markus Bordihn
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
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameLog;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.CaptureComparison;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InteractionClientTest extends ClientTestBase {

  private static final Pattern JOIN_WELCOME_LINE =
      Pattern.compile("\\[CHAT\\] Welcome .+! Test content is active\\.");
  private static final String JOIN_ONCE_FACT =
      "dqse.internal.interaction_once.dqse_test.join_welcome";
  private static final float LOOK_UP = -90.0f;
  private static final float LOOK_DOWN = 90.0f;
  private static final long TITLE_FADE_IN_TICKS = 15;
  private static final long TITLE_GONE_TICKS = 100;
  private static final long REJOIN_SETTLE_TICKS = 40;
  private static final long MINIMUM_TITLE_PIXELS = 400;

  @Test
  @DisplayName("Using a compass in the air sends the data pack chat message")
  void compassUseSendsChatMessage() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    enableTestMode();
    client.equip("minecraft:compass");

    awaitChatLine(client::useHeldItem, "The compass hums.");
  }

  @Test
  @DisplayName("Using paper in the air opens the guide dialog")
  void paperUseOpensGuideDialog() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    enableTestMode();
    client.equip("minecraft:paper");

    client.useHeldItem();

    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text("[fact] Tell me a secret")));
  }

  @Test
  @DisplayName("Using a book in the air opens the courier dialog, not the guide")
  void bookUseOpensCourierDialog() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    enableTestMode();
    client.equip("minecraft:book");

    client.useHeldItem();

    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS), Until.widgetPresent(By.text("Goodbye")));
    client.assertState(Until.not(Until.widgetPresent(By.text("[fact] Tell me a secret"))));
  }

  @Test
  @DisplayName("Item use without the test mode fact opens nothing")
  void itemUseWithoutFactOpensNothing() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    client.equip("minecraft:paper");

    client.useHeldItem();

    client.await(Until.ticksElapsed(REJOIN_SETTLE_TICKS));
    client.assertState(Until.noScreen());
  }

  @Test
  @DisplayName("Entering the spawn area shows the area title on screen")
  void enteringSpawnAreaShowsTitle() {
    buildPlatform(0, 0);
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_DOWN);
    enableTestMode();

    client.teleport(0.5, STANDING_Y, 0.5, 0.0f, LOOK_DOWN);
    client.await(Until.ticksElapsed(TITLE_FADE_IN_TICKS));
    String titleFrame = client.retainFrame();
    client.saveScreenshot("area_title");
    client.await(Until.ticksElapsed(TITLE_GONE_TICKS));

    CaptureComparison titleChanges = changesInTitleBandSince(titleFrame);
    assertTrue(
        titleChanges.changedPixels() >= MINIMUM_TITLE_PIXELS,
        "No area title was drawn: " + titleChanges);
  }

  @Test
  @DisplayName("Join interaction fires on the first rejoin only and again after its fact is reset")
  void joinInteractionFiresOnce() {
    enableTestMode();
    client.runCommandSilently("dqse fact remove " + JOIN_ONCE_FACT);

    GameLog.Mark firstJoin = client.gameLog().mark();
    client.reopenWorld();
    client.awaitLogLine(firstJoin, JOIN_WELCOME_LINE);

    GameLog.Mark secondJoin = client.gameLog().mark();
    client.reopenWorld();
    client.await(Until.ticksElapsed(REJOIN_SETTLE_TICKS));
    List<String> secondJoinLines = client.gameLog().linesSince(secondJoin);
    assertTrue(
        secondJoinLines.stream().noneMatch(line -> JOIN_WELCOME_LINE.matcher(line).find()),
        "The once join interaction fired on the second join");

    runModCommand("dqse fact remove " + JOIN_ONCE_FACT);
    GameLog.Mark thirdJoin = client.gameLog().mark();
    client.reopenWorld();
    client.awaitLogLine(thirdJoin, JOIN_WELCOME_LINE);
    client.await(Until.ticksElapsed(TITLE_GONE_TICKS));
  }

  @AfterEach
  void emptyInventory() {
    client.clearInventory();
  }
}
