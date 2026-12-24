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
import java.util.Locale;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DialogStyleClientTest extends ClientTestBase {

  private static final String FIRST_CHOICE = "Standard";
  private static final String LAST_CHOICE = "Goodbye";
  private static final String BACK_CHOICE = "Back";
  private static final String LONG_TEXT_CHOICE = "Long text";
  private static final String GROWING_TEXT_CHOICE = "Growing text";
  private static final String TEXT_ONLY_CHOICE = "Text only";
  private static final int TEXT_X = 100;
  private static final int TEXT_Y = 165;
  private static final int TEXT_SCROLLBAR_X = 403;
  private static final int TEXT_SCROLLBAR_TOP_Y = 157;
  private static final int MENU_ROWS = 8;
  private static final long TYPEWRITER_TICKS = 120;
  private static final long CHANGED_TEXT_PIXELS = 500;
  private static final long RENDER_NOISE_PIXELS = 100;

  private static void openStyleMenu() {
    client.runCommand(
        "dqse dialog open dqse_test:styles",
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text(FIRST_CHOICE)));
  }

  private static void openStyle(String menuChoice) {
    openStyleMenu();
    scrollToChoice(menuChoice);
    clickDialogChoice(menuChoice);
  }

  private static void openStyleWithBackChoice(String menuChoice) {
    openStyle(menuChoice);
    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS), Until.widgetPresent(By.text(BACK_CHOICE)));
  }

  private static void scrollToChoice(String menuChoice) {
    for (int row = 0; row < MENU_ROWS; row++) {
      if (client.findWidget(By.text(menuChoice)).isPresent()) {
        return;
      }

      client.pressKey("page_down");
    }
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("Every dialog style opens, places its choices and leads back to another style")
  @CsvSource({
    "Standard, STANDARD_PANEL, 10, 275",
    "'Standard, portrait right', STANDARD_PANEL, 10, 275",
    "Plain, STANDARD_PANEL, 10, 275",
    "Letterbox, BOTTOM_BAR, 280, 130",
    "Novel, NOVEL, 40, 347",
    "Tavern, BOTTOM_BAR, 16, 395",
    "Parchment, BOTTOM_BAR, 16, 395",
    "Dungeon, BOTTOM_BAR, 16, 395",
    "Ornate, BOTTOM_BAR, 16, 395",
    "Custom theme, BOTTOM_BAR, 16, 395",
    "Custom background, STANDARD_PANEL, 10, 275",
    "Missing theme, STANDARD_PANEL, 10, 275"
  })
  void styleIsShownAndUsable(
      String menuChoice, ThemeFrame themeFrame, int choicesX, int choicesWidth) {
    openStyleWithBackChoice(menuChoice);
    assertThemedWidgetPosition(By.text(BACK_CHOICE), choicesX, choicesWidth);
    client.await(Until.ticksElapsed(TYPEWRITER_TICKS));
    client.saveScreenshot(
        "style_" + menuChoice.replaceAll("\\W+", "_").toLowerCase(Locale.ROOT));

    clickDialogChoice(BACK_CHOICE, themeFrame);

    client.await(Until.widgetPresent(By.text(FIRST_CHOICE)));
  }

  @ParameterizedTest(name = "GUI scale {0}")
  @DisplayName("A choice list longer than its panel scrolls to the last choice")
  @ValueSource(ints = {2, 3})
  void longChoiceListScrollsToTheLastChoice(int guiScale) {
    client.renderSettings(Parameters.of().with("guiScale", guiScale));
    try {
      openStyleMenu();
      client.assertState(Until.not(Until.widgetPresent(By.text(LAST_CHOICE))));
      client.saveScreenshot("choices_top_scale_" + guiScale);

      scrollToChoice(LAST_CHOICE);

      client.await(
          Until.widgetPresent(By.text(LAST_CHOICE)),
          Until.not(Until.widgetPresent(By.text(FIRST_CHOICE))));
      client.saveScreenshot("choices_bottom_scale_" + guiScale);
      clickDialogChoice(LAST_CHOICE);
      client.await(Until.noScreen());
    } finally {
      client.renderSettings(Parameters.of().with("guiScale", 2));
    }
  }

  @Test
  @DisplayName("Long text continues on the next page and keeps it when the window is resized")
  void longTextContinuesOnTheNextPage() {
    openStyleWithBackChoice(LONG_TEXT_CHOICE);
    client.pressKey("space");
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.saveScreenshot("long_text_first_page");
    String firstPage = client.retainFrame();
    client.await(Until.ticksElapsed(TYPEWRITER_TICKS));
    awaitBackToBaseline(firstPage, ClientTestBase::changesSince, RENDER_NOISE_PIXELS);

    client.pressKey("space");
    client.pressKey("space");

    awaitChangesSince(firstPage, ClientTestBase::changesSince, CHANGED_TEXT_PIXELS);
    client.saveScreenshot("long_text_second_page");

    String secondPage = client.retainFrame();
    client.renderSettings(Parameters.of().with("guiScale", 3));
    client.renderSettings(Parameters.of().with("guiScale", 2));
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    awaitBackToBaseline(secondPage, ClientTestBase::changesSince, RENDER_NOISE_PIXELS);
    clickDialogChoice(BACK_CHOICE, ThemeFrame.BOTTOM_BAR);
    client.await(Until.widgetPresent(By.text(FIRST_CHOICE)));
  }

  @Test
  @DisplayName("Long text is turned by click, scroll bar and mouse wheel")
  void longTextFollowsTheMouse() {
    openStyleWithBackChoice(LONG_TEXT_CHOICE);
    clickAtThemePosition(TEXT_X, TEXT_Y, ThemeFrame.BOTTOM_BAR);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    String firstPage = client.retainFrame();

    clickAtThemePosition(TEXT_X, TEXT_Y, ThemeFrame.BOTTOM_BAR);
    awaitChangesSince(firstPage, ClientTestBase::changesSince, CHANGED_TEXT_PIXELS);
    clickAtThemePosition(TEXT_SCROLLBAR_X, TEXT_SCROLLBAR_TOP_Y, ThemeFrame.BOTTOM_BAR);
    awaitBackToBaseline(firstPage, ClientTestBase::changesSince, RENDER_NOISE_PIXELS);

    client.input().mouseScroll(Parameters.of().with("delta", -1));
    awaitChangesSince(firstPage, ClientTestBase::changesSince, CHANGED_TEXT_PIXELS);
    client.input().mouseScroll(Parameters.of().with("delta", 1));
    awaitBackToBaseline(firstPage, ClientTestBase::changesSince, RENDER_NOISE_PIXELS);
  }

  @Test
  @DisplayName("Long text in a growing panel is shown completely on one page")
  void growingPanelShowsTheWholeText() {
    openStyleWithBackChoice(GROWING_TEXT_CHOICE);
    client.pressKey("space");
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.saveScreenshot("growing_text");
    String wholeText = client.retainFrame();

    client.pressKey("space");
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));

    awaitBackToBaseline(wholeText, ClientTestBase::changesSince, RENDER_NOISE_PIXELS);
    clickDialogChoice(BACK_CHOICE, ThemeFrame.BOTTOM_BAR);
    client.await(Until.widgetPresent(By.text(FIRST_CHOICE)));
  }

  @Test
  @DisplayName("A dialog without buttons is closed with the space key after its last page")
  void textWithoutButtonsIsClosedWithTheSpaceKey() {
    openStyle(TEXT_ONLY_CHOICE);
    client.await(Until.not(Until.widgetPresent(By.text(TEXT_ONLY_CHOICE))));
    client.assertState(Until.not(Until.widgetPresent(By.text("Close"))));

    client.pressKey("space");
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.assertState(Until.screenInstanceOf(DIALOG_SCREEN_CLASS));
    client.saveScreenshot("text_only");

    client.pressKey("space");
    client.await(Until.noScreen());
  }
}
