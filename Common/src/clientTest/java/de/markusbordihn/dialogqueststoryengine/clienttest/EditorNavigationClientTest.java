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
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EditorNavigationClientTest extends EditorClientTestBase {

  private static final By CLOSE_ALL_BUTTON = By.text("x", 0);
  private static final By CLOSE_SCREEN_BUTTON = By.text("x", 1);
  private static final By OPEN_BUTTON = By.text("Open");
  private static final By START_QUEST_BUTTON = By.text("Start Quest");
  private static final By SEARCH_FIELD = textField(0);
  private static final List<String> CHECKS_FOR_TILES_WITH_CAPTION =
      List.of("outside", "textOverflow", "rawTranslationKey");

  private static void openInteractionOverview() {
    client.runCommand(
        "dqse interactions",
        Until.screenInstanceOf(EDITOR_SCREEN_CLASS),
        Until.widgetPresent(By.text("Interaction Overview")));
  }

  private static void openMainMenu() {
    openInteractionOverview();
    client.clickAndAwait(HOME_BUTTON, Until.widgetPresent(MAIN_MENU_SUBTITLE));
  }

  private static void openSection(String section) {
    openMainMenu();
    client.clickAndAwait(
        By.text(section),
        Until.not(Until.widgetPresent(MAIN_MENU_SUBTITLE)),
        Until.widgetPresent(By.text("Home")));
  }

  private static void selectRow(String entryId, By runButton) {
    client.assertState(Until.not(Until.widgetEnabled(runButton)));
    client.click(By.text(entryId));
    client.await(Until.widgetEnabled(runButton));
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.assertState(Until.screenInstanceOf(EDITOR_SCREEN_CLASS));
  }

  @ParameterizedTest(name = "GUI scale {0}")
  @DisplayName("The main menu fits on the screen")
  @ValueSource(ints = {2, 3})
  void mainMenuFitsOnTheScreen(int guiScale) {
    client.renderSettings(Parameters.of().with("guiScale", guiScale));
    try {
      openMainMenu();
      client.saveScreenshot("main_menu_scale_" + guiScale);
      client.assertLayoutClean(CHECKS_FOR_TILES_WITH_CAPTION, List.of());
    } finally {
      client.renderSettings(Parameters.of().with("guiScale", 2));
    }
  }

  @Test
  @DisplayName("Using the wand in the air opens the main menu")
  void wandUsedInTheAirOpensTheMainMenu() {
    standOnPlatform(PLATFORM_X, 0, 0.0f, -90.0f);
    client.equip(INTERACTION_WAND);
    client.useHeldItem();
    client.await(
        Until.screenInstanceOf(EDITOR_SCREEN_CLASS), Until.widgetPresent(MAIN_MENU_SUBTITLE));
    client.assertState(Until.not(Until.widgetPresent(By.text("Tasks"))));
  }

  @ParameterizedTest(name = "{0} at GUI scale {2}")
  @DisplayName("Every section opens from the main menu, shows its content and leads back")
  @CsvSource({
    "Interactions, Interaction Overview, 2",
    "Dialogs, dqse_test:guide, 2",
    "Quests, dqse_example:first_quest, 2",
    "Stories, dqse_example:builtin_intro, 2",
    "Themes, dialog_quest_and_story_engine:default_holopad,2",
    "Interactions, Interaction Overview, 3",
    "Dialogs, dqse_example:hello, 3",
    "Quests, dqse_example:first_quest, 3",
    "Stories, dqse_example:builtin_intro, 3",
    "Themes, dialog_quest_and_story_engine:default_holopad,3"
  })
  void everySectionOpensFromTheMainMenu(String section, String expectedText, int guiScale) {
    client.renderSettings(Parameters.of().with("guiScale", guiScale));
    try {
      openMainMenu();
      client.clickAndAwait(
          By.text(section),
          Until.not(Until.widgetPresent(MAIN_MENU_SUBTITLE)),
          Until.widgetPresent(By.text(expectedText)));
      client.assertLayoutClean();
      client.saveScreenshot(section + "_scale_" + guiScale);
      client.clickAndAwait(By.text("Home"), Until.widgetPresent(MAIN_MENU_SUBTITLE));
    } finally {
      client.renderSettings(Parameters.of().with("guiScale", 2));
    }
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("Searching a section keeps the matching rows and clearing it restores all")
  @CsvSource({
    "Dialogs, merchant, dqse_example:merchant, dqse_test:guide",
    "Quests, hunt_quest, dqse_example:hunt_quest, dqse_test:kill_quest",
    "Quests, Overview Quest, dqse_test:overview_quest, dqse_test:kill_quest",
    "Themes, holopad, dialog_quest_and_story_engine:default_holopad,"
        + " dialog_quest_and_story_engine:default_quest_flow"
  })
  void searchFiltersTheRows(String section, String query, String match, String other) {
    openSection(section);
    client.await(Until.widgetPresent(By.text(match)), Until.widgetPresent(By.text(other)));

    client.type(SEARCH_FIELD, query, true);
    client.await(
        Until.widgetPresent(By.text(match)), Until.not(Until.widgetPresent(By.text(other))));

    client.type(SEARCH_FIELD, "no such entry", true);
    client.await(Until.not(Until.widgetPresent(By.text(match))));

    client.type(SEARCH_FIELD, "", true);
    client.await(Until.widgetPresent(By.text(match)), Until.widgetPresent(By.text(other)));
  }

  @Test
  @DisplayName("A dialog row is selected with a click and opened with the button")
  void selectedDialogIsOpenedWithTheButton() {
    openSection("Dialogs");
    selectRow("dqse_example:merchant", OPEN_BUTTON);
    client.clickAndAwait(
        OPEN_BUTTON,
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text("Show me what you have.")));
  }

  @Test
  @DisplayName("A quest row is selected with a click, only the button starts the quest")
  void selectedQuestIsStartedWithTheButton() {
    openSection("Quests");
    selectRow("dqse_test:overview_quest", START_QUEST_BUTTON);
    client.clickAndAwait(By.text("Copy ID"), Until.widgetPresent(By.text("Copied")));
    client.saveScreenshot("quest_overview_selected");
    client.assertLayoutClean();
    client.click(By.text("dqse_example:first_quest"));
    client.await(Until.widgetPresent(By.text("Copy ID")));
    client.click(By.text("dqse_test:overview_quest"));
    client.await(Until.widgetPresent(By.text("Copied")));

    awaitChatLine(
        () -> client.click(START_QUEST_BUTTON), "Quest started: dqse_test:overview_quest");
  }

  @Test
  @DisplayName("A story row is selected with a click and opened with the button")
  void selectedStoryIsOpenedWithTheButton() {
    openSection("Stories");
    selectRow("dqse_example:builtin_intro", OPEN_BUTTON);
    client.clickAndAwait(OPEN_BUTTON, Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS));
  }

  @Test
  @DisplayName("Saved interactions are listed, can be searched and open from the overview")
  void savedInteractionIsListedInTheOverview() {
    placeTargetBlock("minecraft:gold_block");
    openInteractionEditor();
    client.type(textField(0), "Gold statue", true);
    saveInteraction();
    closeEditor();

    openInteractionOverview();
    client.await(Until.widgetPresent(By.text("Gold statue")));
    client.saveScreenshot("interaction_overview_with_entry");
    client.assertLayoutClean();
    client.type(SEARCH_FIELD, "silver", true);
    client.await(Until.not(Until.widgetPresent(By.text("Gold statue"))));
    client.type(SEARCH_FIELD, "gold", true);
    client.await(Until.widgetPresent(By.text("Gold statue")));
    client.clickAndAwait(
        By.text("Gold statue"),
        Until.widgetPresent(EDIT_ACTIONS_BUTTON),
        Until.widgetPresent(By.text("Remove")));
  }

  @Test
  @DisplayName("The title bar button closes one screen, the breadcrumb button closes all")
  void closeButtonsCloseOneOrAllScreens() {
    openSection("Dialogs");
    client.clickAndAwait(CLOSE_SCREEN_BUTTON, Until.widgetPresent(MAIN_MENU_SUBTITLE));
    client.clickAndAwait(CLOSE_ALL_BUTTON, Until.noScreen());
  }

  @Test
  @DisplayName("The theme switch changes between dark and light mode on every screen")
  void themeSwitchTogglesTheMode() {
    openMainMenu();
    client.await(Until.widgetPresent(By.text("Dark mode")));
    String darkFrame = client.retainFrame();

    client.clickAndAwait(By.text("Dark mode"), Until.widgetPresent(By.text("Light mode")));
    awaitChangesSince(darkFrame, ClientTestBase::changesSince, 10_000);
    client.saveScreenshot("main_menu_light_mode");
    client.clickAndAwait(
        By.text("Quests"), Until.not(Until.widgetPresent(MAIN_MENU_SUBTITLE)));
    client.await(Until.widgetPresent(By.text("Light mode")));

    client.clickAndAwait(By.text("Light mode"), Until.widgetPresent(By.text("Dark mode")));
  }
}
