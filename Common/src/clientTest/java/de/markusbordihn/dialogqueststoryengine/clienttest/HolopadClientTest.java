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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HolopadClientTest extends ClientTestBase {

  private static final String HOLOPAD_BLOCK = "dialog_quest_and_story_engine:holopad";
  private static final String INTRO_STORY = "dqse_example:builtin_intro";
  private static final By NEXT_BUTTON = By.text("Next >");
  private static final By PREVIOUS_BUTTON = By.text("< Prev");
  private static final By REPLAY_BUTTON = By.text("Replay");
  private static final By CLOSE_BUTTON = By.text("Close");
  private static final int HOLOPAD_X = OUTSIDE_TEST_AREA_X;
  private static final int HOLOPAD_Y = STANDING_Y;
  private static final int HOLOPAD_Z = 3;
  private static final int THEME_TEXT_X = 18;
  private static final int NAVIGATION_BUTTON_WIDTH = 40;
  private static final float LOOK_FORWARD = 0.0f;

  private static void placeConfiguredHolopad() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_FORWARD);
    client.clearInventory();
    client.setBlock(HOLOPAD_X, HOLOPAD_Y, HOLOPAD_Z, HOLOPAD_BLOCK);
    runModCommand(
        "dqse holopad set story " + HOLOPAD_X + " " + HOLOPAD_Y + " " + HOLOPAD_Z + " "
            + INTRO_STORY);
  }

  private static void openStoryPreview() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_FORWARD);
    client.runCommand(
        "dqse story preview " + INTRO_STORY,
        Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS),
        Until.widgetPresent(NEXT_BUTTON));
  }

  private static void openHolopad() {
    client.openBlockScreen(
        HOLOPAD_X,
        HOLOPAD_Y,
        HOLOPAD_Z,
        Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS),
        Until.widgetPresent(NEXT_BUTTON));
  }

  @Test
  @DisplayName("Right-clicking a holopad opens the story, pages navigate and escape closes")
  void holopadBlockOpensStoryNavigatesAndCloses() {
    placeConfiguredHolopad();

    openHolopad();
    client.saveScreenshot("holopad_first_page");
    client.assertState(Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)));
    client.await(Until.widgetEnabled(NEXT_BUTTON));

    clickHolopadButton(NEXT_BUTTON);

    client.await(Until.widgetEnabled(PREVIOUS_BUTTON));
    client.saveScreenshot("holopad_second_page");
    clickHolopadButton(PREVIOUS_BUTTON);
    client.await(Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)));
    client.pressKey("escape");
    client.await(Until.noScreen());
  }

  @Test
  @DisplayName("Reopening a holopad story after leaving it starts on the first page again")
  void reopenedHolopadStoryStartsOnFirstPage() {
    placeConfiguredHolopad();
    openHolopad();
    clickHolopadButton(NEXT_BUTTON);
    client.await(Until.widgetEnabled(PREVIOUS_BUTTON));
    client.pressKey("escape");
    client.await(Until.noScreen());

    openHolopad();

    client.assertState(Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)));
    client.await(Until.widgetEnabled(NEXT_BUTTON));
  }

  @Test
  @DisplayName("Story preview command opens the story in its theme without a holopad block")
  void storyPreviewCommandOpensStoryScreen() {
    openStoryPreview();

    assertThemedWidgetPosition(PREVIOUS_BUTTON, THEME_TEXT_X, NAVIGATION_BUTTON_WIDTH);
  }

  @Test
  @DisplayName("Arrow keys and the mouse wheel turn the pages")
  void arrowKeysAndMouseWheelTurnPages() {
    openStoryPreview();

    client.pressKey("right");
    client.await(Until.widgetEnabled(PREVIOUS_BUTTON), Until.not(Until.widgetEnabled(NEXT_BUTTON)));
    client.pressKey("left");
    client.await(Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)), Until.widgetEnabled(NEXT_BUTTON));

    client.input().mouseScroll(Parameters.of().with("delta", -1));
    client.await(Until.widgetEnabled(PREVIOUS_BUTTON));
    client.input().mouseScroll(Parameters.of().with("delta", 1));
    client.await(Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)));
  }

  @Test
  @DisplayName("Space completes the last page, replay restarts the story and close ends it")
  void spaceReplayAndCloseControlTheStory() {
    openStoryPreview();
    client.pressKey("right");
    client.await(Until.widgetEnabled(PREVIOUS_BUTTON));
    client.assertState(Until.not(Until.widgetEnabled(REPLAY_BUTTON)));

    client.pressKey("space");
    client.await(Duration.ofSeconds(1), Until.widgetEnabled(REPLAY_BUTTON));
    client.saveScreenshot("holopad_replay");

    clickHolopadButton(REPLAY_BUTTON);
    client.await(
        Until.not(Until.widgetEnabled(PREVIOUS_BUTTON)),
        Until.not(Until.widgetEnabled(REPLAY_BUTTON)));

    clickHolopadButton(CLOSE_BUTTON);
    client.await(Until.noScreen());
  }

  @AfterEach
  void removeHolopad() {
    client.runCommandSilently(
        "dqse holopad clear " + HOLOPAD_X + " " + HOLOPAD_Y + " " + HOLOPAD_Z);
    client.setBlock(HOLOPAD_X, HOLOPAD_Y, HOLOPAD_Z, "minecraft:air");
  }
}
