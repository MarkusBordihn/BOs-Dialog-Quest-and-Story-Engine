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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiBounds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ActionEditorClientTest extends EditorClientTestBase {

  private static final String TARGET_BLOCK = "minecraft:gold_block";
  private static final String INTRO_STORY = "dqse_example:builtin_intro";
  private static final String CHEST_SCREEN_CLASS =
      "net.minecraft.client.gui.screens.inventory.ContainerScreen";
  private static final By UPDATE_BUTTON = By.text("Update");
  private static final By EDIT_BUTTON = By.text("Edit");
  private static final By REMOVE_BUTTON = By.text("Remove");
  private static final By NO_CONDITION = By.text("Always (no condition)");

  private static void typePriority(int textFieldIndex, int priority) {
    client.type(textField(textFieldIndex), String.valueOf(priority), true);
  }

  @Test
  @DisplayName("A story action added with the wand editor opens that story on right-click")
  void storyActionAddedInEditorOpensStory() {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    client.saveScreenshot("interaction_editor");
    openActionEditor();
    client.saveScreenshot("action_editor");
    fillAction("Open Story", INTRO_STORY, null);
    addActionAndAwaitSummary("Open Story: " + INTRO_STORY);
    client.saveScreenshot("action_editor_story_added");
    saveInteraction();
    closeEditor();

    useTargetWithoutWand();

    client.await(Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS));
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("Every action type can be added, saved and loaded again with its values")
  @CsvSource({
    "Open Story, dqse_example:builtin_intro, , Open Story: dqse_example:builtin_intro",
    "Open Interactive Story, dqse_test:guide_story, ,"
        + " Open Interactive Story: dqse_test:guide_story",
    "Open Dialog, dqse_test:guide, , Open Dialog: dqse_test:guide",
    "Start Quest, dqse_test:kill_quest, , Start Quest: dqse_test:kill_quest",
    "Complete Quest, dqse_test:kill_quest, , Complete Quest: dqse_test:kill_quest",
    "Fail Quest, dqse_test:kill_quest, , Fail Quest: dqse_test:kill_quest",
    "Advance Quest Step, dqse_test:kill_quest, hunt,"
        + " Advance Quest Step: dqse_test:kill_quest / hunt",
    "Unlock Story, dqse_example:builtin_intro, , Unlock Story: dqse_example:builtin_intro",
    "Mark Story Read, dqse_example:builtin_intro, , Mark Story Read: dqse_example:builtin_intro",
    "Set Fact, dqse_test.editor, 5, Set Fact: dqse_test.editor = 5",
    "Remove Fact, dqse_test.editor, , Remove Fact: dqse_test.editor",
    "Give Item, minecraft:emerald, 3, Give Item: minecraft:emerald x3",
    "Give Experience, 100, , Give Experience: 100 xp",
    "Run Command, /say hello, , Run Command: /say hello",
    "Run Function, dqse_test:mark_executed, , Run Function: dqse_test:mark_executed",
    "Send Message, Hello editor, Guide, Send Message: <Guide> Hello editor"
  })
  void everyActionTypeIsSavedAndLoadedAgain(
      String actionType, String firstValue, String secondValue, String summary) {
    placeTargetBlock(TARGET_BLOCK);
    addActionToTarget(actionType, firstValue, secondValue, summary);

    openInteractionEditor();
    openActionEditor();
    client.await(Until.widgetPresent(By.text(summary)));
    client.clickAndAwait(EDIT_BUTTON, Until.widgetPresent(UPDATE_BUTTON));

    if (client.findWidget(By.text(firstValue)).isEmpty()) {
      assertEquals(firstValue, client.widget(textField(0)).string("value"));
    }
    if (secondValue != null) {
      boolean firstIsReference = client.findWidget(By.text(firstValue)).isPresent();
      assertEquals(
          secondValue, client.widget(textField(firstIsReference ? 0 : 1)).string("value"));
    }
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("Every condition type can be added, saved and loaded again with priority")
  @CsvSource({
    "Fact equals, dqse_test.flag, true, if dqse_test.flag = true",
    "Fact exists, dqse_test.flag, , if has dqse_test.flag",
    "Has item, minecraft:paper, 2, if minecraft:paper x2",
    "Quest completed, dqse_test:kill_quest, , if dqse_test:kill_quest completed",
    "Quest active, dqse_test:kill_quest, , if dqse_test:kill_quest active",
    "Story read, dqse_example:builtin_intro, , if read dqse_example:builtin_intro"
  })
  void everyConditionTypeIsSavedAndLoadedAgain(
      String conditionType, String firstValue, String secondValue, String conditionSummary) {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    openActionEditor();
    fillAction("Give Experience", "7", null);
    typePriority(1, 5);
    selectOption(NO_CONDITION, conditionType);
    int secondConditionField = fillReferenceOrTextField(2, firstValue);
    if (secondValue != null) {
      client.type(textField(secondConditionField), secondValue, true);
    }
    String summary = "Give Experience: 7 xp  [P5]  [" + conditionSummary + "]";
    addActionAndAwaitSummary(summary);
    client.saveScreenshot("action_editor_condition");
    saveInteraction();
    closeEditor();

    openInteractionEditor();
    openActionEditor();
    client.await(Until.widgetPresent(By.text(summary)));
    client.clickAndAwait(
        EDIT_BUTTON,
        Until.widgetPresent(UPDATE_BUTTON),
        Until.widgetPresent(By.text(conditionType)));
    assertEquals("5", client.widget(textField(1)).string("value"));
  }

  @Test
  @DisplayName("An action with an unfinished condition cannot be added or saved")
  void unfinishedConditionBlocksAddAndSave() {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    openActionEditor();
    fillAction("Give Experience", "7", null);
    client.await(Until.widgetEnabled(ADD_BUTTON));
    selectOption(NO_CONDITION, "Fact exists");
    client.await(
        Until.not(Until.widgetEnabled(ADD_BUTTON)), Until.not(Until.widgetEnabled(SAVE_BUTTON)));
    client.saveScreenshot("action_editor_unfinished_condition");

    client.type(textField(2), "dqse_test.flag", true);
    client.await(Until.widgetEnabled(ADD_BUTTON), Until.widgetEnabled(SAVE_BUTTON));
    client.click(By.text("Clear"));
    client.await(
        Until.widgetPresent(NO_CONDITION), Until.not(Until.widgetEnabled(SAVE_BUTTON)));
  }

  @Test
  @DisplayName("Editing an action replaces it and the new value survives a world restart")
  void editedActionReplacesTheOldOneAndSurvivesRestart() {
    placeTargetBlock(TARGET_BLOCK);
    addActionToTarget("Send Message", "Old text", null, "Send Message: Old text");

    openInteractionEditor();
    openActionEditor();
    client.clickAndAwait(EDIT_BUTTON, Until.widgetPresent(UPDATE_BUTTON));
    client.type(textField(0), "New text", true);
    client.clickAndAwait(
        UPDATE_BUTTON,
        Until.widgetPresent(By.text("Send Message: New text")),
        Until.not(Until.widgetPresent(By.text("Send Message: Old text"))));
    saveInteraction();
    closeEditor();
    client.reopenWorld();
    client.equip(INTERACTION_WAND);

    openInteractionEditor();
    openActionEditor();
    client.await(Until.widgetPresent(By.text("Send Message: New text")));
    closeEditor();
    client.clearInventory();
    awaitChatLine(ActionEditorClientTest::useTargetWithoutWand, "New text");
  }

  @Test
  @DisplayName("Deleting an action asks first and only takes effect after saving")
  void deletingAnActionAsksForConfirmation() {
    placeTargetBlock(TARGET_BLOCK);
    addActionToTarget("Send Message", "Delete me", null, "Send Message: Delete me");
    By summary = By.text("Send Message: Delete me");

    openInteractionEditor();
    openActionEditor();
    client.clickAndAwait(REMOVE_BUTTON, Until.widgetPresent(DELETE_BUTTON));
    client.saveScreenshot("delete_action_confirmation");
    client.clickAndAwait(By.text("Cancel"), Until.not(Until.widgetPresent(DELETE_BUTTON)));
    client.await(Until.widgetPresent(summary));
    deleteActionInDraft(summary);
    client.clickAndAwait(By.text("Cancel"), Until.widgetPresent(EDIT_ACTIONS_BUTTON));

    openActionEditor();
    client.await(Until.widgetPresent(summary));
    deleteActionInDraft(summary);
    saveInteraction();
    closeEditor();
    openInteractionEditor();
    openActionEditor();
    client.assertState(Until.not(Until.widgetPresent(summary)));
  }

  private static void deleteActionInDraft(By summary) {
    client.clickAndAwait(REMOVE_BUTTON, Until.widgetPresent(DELETE_BUTTON));
    client.clickAndAwait(
        DELETE_BUTTON,
        Until.not(Until.widgetPresent(DELETE_BUTTON)),
        Until.not(Until.widgetPresent(summary)));
  }

  @Test
  @DisplayName("Escape, the breadcrumb and editing another action ask before a draft is dropped")
  void leavingWithADraftAsksFirst() {
    placeTargetBlock(TARGET_BLOCK);
    addActionToTarget("Send Message", "Saved text", null, "Send Message: Saved text");
    openInteractionEditor();
    openActionEditor();
    client.type(textField(0), "Draft text", true);

    client.clickAndAwait(EDIT_BUTTON, Until.widgetPresent(DISCARD_BUTTON));
    client.clickAndAwait(By.text("Cancel"), Until.not(Until.widgetPresent(DISCARD_BUTTON)));
    assertEquals("Draft text", client.widget(textField(0)).string("value"));
    client.pressKey("escape");
    client.await(Until.widgetPresent(DISCARD_BUTTON));
    client.saveScreenshot("discard_confirmation");
    client.assertLayoutClean();
    client.pressKey("escape");
    client.await(Until.not(Until.widgetPresent(DISCARD_BUTTON)));
    assertEquals("Draft text", client.widget(textField(0)).string("value"));

    client.clickAndAwait(HOME_BUTTON, Until.widgetPresent(DISCARD_BUTTON));
    client.clickAndAwait(DISCARD_BUTTON, Until.widgetPresent(MAIN_MENU_SUBTITLE));
    client.pressKey("escape");
    client.await(Until.noScreen());
  }

  @Test
  @DisplayName("Leaving with Cancel keeps the saved actions unchanged")
  void cancelDiscardsTheDraft() {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    openActionEditor();
    client.assertState(
        Until.not(Until.widgetEnabled(SAVE_BUTTON)), Until.not(Until.widgetEnabled(ADD_BUTTON)));
    fillAction("Send Message", "Never saved", null);
    addActionAndAwaitSummary("Send Message: Never saved");
    client.clickAndAwait(By.text("Cancel"), Until.widgetPresent(EDIT_ACTIONS_BUTTON));

    openActionEditor();
    client.assertState(Until.not(Until.widgetPresent(By.text("Send Message: Never saved"))));
  }

  @ParameterizedTest(name = "cancel default action: {0}")
  @DisplayName("The cancel default action checkbox decides whether the chest still opens")
  @ValueSource(booleans = {true, false})
  void cancelDefaultActionKeepsTheChestClosed(boolean cancelDefaultAction) {
    placeTargetBlock("minecraft:chest");
    openInteractionEditor();
    openActionEditor();
    fillAction("Send Message", "The chest speaks.", null);
    addActionAndAwaitSummary("Send Message: The chest speaks.");
    if (cancelDefaultAction) {
      client.click(By.text("Cancel default action (e.g. don't open the chest)"));
      client.awaitWidget(
          By.text("Cancel default action (e.g. don't open the chest)"),
          checkbox -> checkbox.string("value").equals("true"));
    }
    saveInteraction();
    closeEditor();

    awaitChatLine(ActionEditorClientTest::useTargetWithoutWand, "The chest speaks.");

    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    assertEquals(!cancelDefaultAction, client.isScreenInstanceOf(CHEST_SCREEN_CLASS));
    if (!cancelDefaultAction) {
      client.closeScreen();
    }
  }

  @Test
  @DisplayName("A failed action shows up as an issue button with its message in the editor")
  void failedActionIsListedInTheEditor() {
    placeTargetBlock(TARGET_BLOCK);
    addActionToTarget(
        "Run Function", "dqse_test:missing", null, "Run Function: dqse_test:missing");
    useTargetWithoutWand();
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.equip(INTERACTION_WAND);

    openInteractionEditor();
    openActionEditor();
    client.clickAndAwait(
        By.text("⚠ 1 issues"), Until.widgetPresent(By.text("Action errors (most recent first)")));
    client.saveScreenshot("action_issues");
    client.clickAndAwait(By.text("Close"), Until.widgetPresent(SAVE_BUTTON));
  }

  @Test
  @DisplayName("A dropdown near the bottom of a small screen opens upwards")
  void dropdownOpensUpwardsWithoutRoomBelow() {
    placeTargetBlock(TARGET_BLOCK);
    client.renderSettings(Parameters.of().with("guiScale", 3));
    try {
      openInteractionEditor();
      openActionEditor();
      scrollTo(ADD_BUTTON);
      double selectBoxTop = GuiBounds.from(client.widget(NO_CONDITION).get("bounds")).y();
      By lastVisibleOption = By.text("Quest active");
      client.clickAndAwait(NO_CONDITION, Until.widgetPresent(lastVisibleOption));
      client.saveScreenshot("condition_dropdown");
      client.assertLayoutClean();
      GuiBounds optionBounds = GuiBounds.from(client.widget(lastVisibleOption).get("bounds"));
      assertTrue(optionBounds.y() + optionBounds.height() <= selectBoxTop, optionBounds::toString);
      client.clickAndAwait(lastVisibleOption, Until.widgetPresent(HOME_BUTTON));
    } finally {
      client.renderSettings(Parameters.of().with("guiScale", 2));
    }
  }

  @ParameterizedTest(name = "GUI scale {0}")
  @DisplayName("The action editor stays usable with several actions on small screens")
  @ValueSource(ints = {2, 3})
  void actionEditorStaysUsableWithSeveralActions(int guiScale) {
    placeTargetBlock(TARGET_BLOCK);
    client.renderSettings(Parameters.of().with("guiScale", guiScale));
    try {
      openInteractionEditor();
      openActionEditor();
      for (int i = 1; i <= 6; i++) {
        if (i == 1) {
          fillAction("Send Message", "Line " + i, null);
        } else {
          scrollTo(By.text("Message:"));
          client.type(textField(0), "Line " + i, true);
        }
        addActionAndAwaitSummary("Send Message: Line " + i);
      }
      client.saveScreenshot("action_editor_six_actions_scale_" + guiScale);
      client.assertLayoutClean();
      saveInteraction();
    } finally {
      client.renderSettings(Parameters.of().with("guiScale", 2));
    }
  }
}
