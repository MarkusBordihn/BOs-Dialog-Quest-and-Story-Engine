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

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.TestArea;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Window;
import org.junit.jupiter.api.AfterEach;

abstract class EditorClientTestBase extends ClientTestBase {

  static final String EDITOR_SCREEN_CLASS =
      "de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen$ScreenWrapper";
  static final String INTERACTION_WAND = "dialog_quest_and_story_engine:interaction_wand";
  static final By MAIN_MENU_SUBTITLE = By.text("Manage interactions and test loaded content");
  static final By HOME_BUTTON = By.text("⌂");
  static final By SAVE_BUTTON = By.text("Save");
  static final By ADD_BUTTON = By.text("Add");
  static final By DELETE_BUTTON = By.text("Delete");
  static final By DISCARD_BUTTON = By.text("Discard");
  static final By EDIT_ACTIONS_BUTTON = By.text("Edit Actions");
  static final int PLATFORM_X = 120;
  static final int TARGET_Z = 3;

  private static final By UNSELECTED_REFERENCE = By.text("—");
  private static final String DEFAULT_ACTION_TYPE = "Open Story";
  private static final int MAXIMUM_STACKED_SCREENS = 10;
  private static final int MAXIMUM_SCROLL_STEPS = 30;
  private static final int SCROLL_STEP = 3;
  private static final int SCROLL_TO_TOP = 100;

  static By textField(int index) {
    return By.role("editbox", index);
  }

  static void placeTargetBlock(String block) {
    standOnPlatform(PLATFORM_X, 0, 0.0f, 0.0f);
    client.fill(TestArea.block(PLATFORM_X, STANDING_Y, TARGET_Z), block);
    client.equip(INTERACTION_WAND);
  }

  static void openInteractionEditor() {
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(
        Until.screenInstanceOf(EDITOR_SCREEN_CLASS), Until.widgetPresent(EDIT_ACTIONS_BUTTON));
  }

  static void openActionEditor() {
    client.clickAndAwait(EDIT_ACTIONS_BUTTON, Until.widgetPresent(By.text("Action Type:")));
  }

  static void selectOption(By selectBox, String option) {
    client.clickAndAwait(selectBox, Until.not(Until.widgetPresent(HOME_BUTTON)));
    By filterField = By.role("editbox");
    if (client.findWidget(filterField).isPresent()) {
      client.type(filterField, option, true);
    }
    client.await(Until.widgetPresent(By.text(option)));
    client.clickAndAwait(
        By.text(option), Until.widgetPresent(HOME_BUTTON), Until.widgetPresent(By.text(option)));
  }

  static void scrollTo(By locator) {
    if (client.findWidget(locator).isPresent()) {
      return;
    }

    Window window = client.api().state().screenGet().window();
    client
        .input()
        .mouseMove(
            Parameters.of()
                .with("x", window.guiWidth() / 2.0)
                .with("y", window.guiHeight() / 2.0));
    scrollBy(SCROLL_TO_TOP);
    for (int i = 0; i < MAXIMUM_SCROLL_STEPS && client.findWidget(locator).isEmpty(); i++) {
      scrollBy(-SCROLL_STEP);
    }
    client.await(Until.widgetPresent(locator));
  }

  private static void scrollBy(int delta) {
    client.input().mouseScroll(Parameters.of().with("delta", delta));
    client.await(Until.ticksElapsed(1));
  }

  static void fillAction(String actionType, String firstValue, String secondValue) {
    if (!actionType.equals(DEFAULT_ACTION_TYPE)) {
      selectOption(By.text(DEFAULT_ACTION_TYPE), actionType);
    }
    int nextTextField = fillReferenceOrTextField(0, firstValue);
    if (secondValue != null) {
      client.type(textField(nextTextField), secondValue, true);
    }
  }

  static int fillReferenceOrTextField(int textFieldIndex, String value) {
    if (client.findWidget(UNSELECTED_REFERENCE).isPresent()) {
      selectOption(UNSELECTED_REFERENCE, value);
      return textFieldIndex;
    }

    client.type(textField(textFieldIndex), value, true);
    return textFieldIndex + 1;
  }

  static void addActionAndAwaitSummary(String summary) {
    scrollTo(ADD_BUTTON);
    client.await(Until.widgetEnabled(ADD_BUTTON));
    client.click(ADD_BUTTON);
    client.await(Until.ticksElapsed(1));
    scrollTo(By.text(summary));
  }

  static void saveInteraction() {
    scrollTo(SAVE_BUTTON);
    client.await(Until.widgetEnabled(SAVE_BUTTON));
    awaitChatLine(() -> client.click(SAVE_BUTTON), "Saved interaction");
  }

  static void addActionToTarget(
      String actionType, String firstValue, String secondValue, String summary) {
    openInteractionEditor();
    openActionEditor();
    fillAction(actionType, firstValue, secondValue);
    addActionAndAwaitSummary(summary);
    saveInteraction();
    closeEditor();
  }

  static void closeEditor() {
    for (int i = 0;
        i < MAXIMUM_STACKED_SCREENS && client.isScreenInstanceOf(EDITOR_SCREEN_CLASS);
        i++) {
      client.pressKey("escape");
      client.await(Until.ticksElapsed(2));
      if (client.findWidget(DISCARD_BUTTON).isPresent()) {
        client.click(DISCARD_BUTTON);
        client.await(Until.ticksElapsed(2));
      }
    }
    client.await(Until.noScreen());
  }

  static void useTargetWithoutWand() {
    client.clearInventory();
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
  }

  @AfterEach
  void removeTargetAndInteractions() {
    closeEditor();
    client.runCommandSilently("dqse clear confirm");
    client.fill(TestArea.block(PLATFORM_X, STANDING_Y, TARGET_Z), "minecraft:air");
    client.clearInventory();
  }
}
