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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.TestArea;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ActionEditorClientTest extends ClientTestBase {

  private static final String EDITOR_SCREEN_CLASS =
      "de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen$ScreenWrapper";
  private static final String INTERACTION_WAND = "dialog_quest_and_story_engine:interaction_wand";
  private static final int PLATFORM_X = 120;
  private static final int TARGET_Z = 3;

  private enum EditorWidget {
    EDIT_ACTIONS_BUTTON(-76, 37),
    STORY_SELECT(-20, -99),
    FIRST_STORY_OPTION(-20, -67),
    ADD_BUTTON(0, 28),
    SAVE_BUTTON(-39, 120);

    private final int offsetFromCenterX;
    private final int offsetFromCenterY;

    EditorWidget(int offsetFromCenterX, int offsetFromCenterY) {
      this.offsetFromCenterX = offsetFromCenterX;
      this.offsetFromCenterY = offsetFromCenterY;
    }

    void click() {
      clickFromScreenCenter(this.offsetFromCenterX, this.offsetFromCenterY);
    }
  }

  @Test
  @DisplayName("A story action added with the wand editor opens that story on right-click")
  void storyActionAddedInEditorOpensStory() {
    standOnPlatform(PLATFORM_X, 0, 0.0f, 0.0f);
    client.fill(TestArea.block(PLATFORM_X, STANDING_Y, TARGET_Z), "minecraft:stone_bricks");
    client.equip(INTERACTION_WAND);
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(Until.screenInstanceOf(EDITOR_SCREEN_CLASS));
    client.saveScreenshot("interaction_editor");

    EditorWidget.EDIT_ACTIONS_BUTTON.click();
    client.saveScreenshot("action_editor");
    EditorWidget.STORY_SELECT.click();
    client.saveScreenshot("action_editor_story_list");
    EditorWidget.FIRST_STORY_OPTION.click();
    EditorWidget.ADD_BUTTON.click();
    client.saveScreenshot("action_editor_story_added");
    awaitChatLine(EditorWidget.SAVE_BUTTON::click, "Saved interaction");
    client.pressKey("escape");
    client.await(Until.noScreen());

    client.clearInventory();
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);

    client.await(Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS));
  }

  @AfterEach
  void closeEditorAndRemoveTarget() {
    if (client.isScreenInstanceOf(EDITOR_SCREEN_CLASS)) {
      client.pressKey("escape");
      client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    }
    if (client.isScreenInstanceOf(EDITOR_SCREEN_CLASS)) {
      client.pressKey("escape");
      client.await(Until.noScreen());
    }
    client.fill(TestArea.block(PLATFORM_X, STANDING_Y, TARGET_Z), "minecraft:air");
    client.clearInventory();
  }
}
