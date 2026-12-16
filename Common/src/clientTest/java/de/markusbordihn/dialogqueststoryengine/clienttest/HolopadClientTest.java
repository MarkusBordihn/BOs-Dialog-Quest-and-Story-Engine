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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HolopadClientTest extends ClientTestBase {

  private static final String HOLOPAD_BLOCK = "dialog_quest_and_story_engine:holopad";
  private static final String INTRO_STORY = "dqse_example:builtin_intro";
  private static final By NEXT_BUTTON = By.text("Next >");
  private static final By PREVIOUS_BUTTON = By.text("< Prev");
  private static final int HOLOPAD_X = OUTSIDE_TEST_AREA_X;
  private static final int HOLOPAD_Y = STANDING_Y;
  private static final int HOLOPAD_Z = 3;
  private static final float LOOK_FORWARD = 0.0f;

  private static void placeConfiguredHolopad() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_FORWARD);
    client.clearInventory();
    client.setBlock(HOLOPAD_X, HOLOPAD_Y, HOLOPAD_Z, HOLOPAD_BLOCK);
    runModCommand(
        "dqse holopad set story " + HOLOPAD_X + " " + HOLOPAD_Y + " " + HOLOPAD_Z + " "
            + INTRO_STORY);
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
  @DisplayName("Story preview command opens the story screen without a holopad block")
  void storyPreviewCommandOpensStoryScreen() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_FORWARD);

    client.runCommand(
        "dqse story preview " + INTRO_STORY,
        Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS),
        Until.widgetPresent(NEXT_BUTTON));
  }

  @AfterEach
  void removeHolopad() {
    client.runCommandSilently(
        "dqse holopad clear " + HOLOPAD_X + " " + HOLOPAD_Y + " " + HOLOPAD_Z);
    client.setBlock(HOLOPAD_X, HOLOPAD_Y, HOLOPAD_Z, "minecraft:air");
  }
}
