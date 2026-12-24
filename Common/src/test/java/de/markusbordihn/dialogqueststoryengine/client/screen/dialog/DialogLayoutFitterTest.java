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

package de.markusbordihn.dialogqueststoryengine.client.screen.dialog;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.client.screen.theme.ChoiceListLayout;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogSizing;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogStyle;
import de.markusbordihn.dialogqueststoryengine.data.theme.BuiltinLayouts;
import de.markusbordihn.dialogqueststoryengine.data.theme.ResolvedLayout;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeGrowth;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeViewport;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import de.markusbordihn.dialogqueststoryengine.theme.ShippedThemeTestSupport;
import de.markusbordihn.dialogqueststoryengine.theme.provider.BuiltinFallbackThemes;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Dialog panels follow their content")
class DialogLayoutFitterTest {

  private static final int GUI_WIDTH = 640;
  private static final int GUI_HEIGHT = 360;
  private static final int LONG_LABEL = 400;
  private static final int SHORT_LABEL = 60;
  private static final int OWN_HEIGHT = 200;
  private static final DialogContentSize SHORT_CONTENT =
      new DialogContentSize(20, 2, SHORT_LABEL);
  private static final DialogContentSize TALL_TEXT = new DialogContentSize(120, 2, SHORT_LABEL);
  private static final DialogContentSize ENDLESS_CONTENT =
      new DialogContentSize(2000, 40, LONG_LABEL);
  private static final DialogPresentation FIXED = sized(DialogSizing.FIXED, Optional.empty());

  private static DialogPresentation sized(DialogSizing sizing, Optional<Integer> height) {
    return new DialogPresentation(
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.of(sizing),
        height,
        Optional.empty());
  }

  private static ResolvedLayout baseLayout(Theme theme) {
    ThemeViewport viewport =
        ThemeViewport.of(
            theme.logicalWidth(),
            theme.logicalHeight(),
            GUI_WIDTH,
            GUI_HEIGHT,
            theme.scaleLimits(),
            theme.anchor());
    return Registries.THEMES.get(theme.layoutId()).orElseThrow().resolve(theme, viewport);
  }

  private static ResolvedLayout fit(
      DialogStyle style, DialogPresentation presentation, DialogContentSize content) {
    Theme theme = ShippedThemeTestSupport.load(style.themeId());
    return DialogLayoutFitter.fit(theme, baseLayout(theme), presentation, content);
  }

  private static ResolvedLayout fitDynamic(DialogStyle style, DialogContentSize content) {
    return fit(style, DialogPresentation.EMPTY, content);
  }

  private static ThemeArea background(ResolvedLayout layout) {
    return layout.area(ThemeSlots.BACKGROUND);
  }

  private static ChoiceListLayout choiceList(ResolvedLayout layout, int choiceCount) {
    return ChoiceListLayout.of(layout.area(ThemeSlots.CHOICES), choiceCount);
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void everyStyleCanGrow(DialogStyle style) {
    assertNotEquals(
        ThemeGrowth.NONE, ShippedThemeTestSupport.load(style.themeId()).growth());
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void longerTextGetsMoreRoomInsideThePanel(DialogStyle style) {
    ResolvedLayout layout = fitDynamic(style, new DialogContentSize(50, 2, SHORT_LABEL));

    ThemeArea text = layout.area(ThemeSlots.TEXT);
    assertTrue(text.height() >= 50, text::toString);
    assertTrue(background(layout).y() <= text.y());
    assertTrue(background(layout).bottom() >= text.bottom());
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void endlessContentStaysInsideTheWindow(DialogStyle style) {
    ResolvedLayout layout = fitDynamic(style, ENDLESS_CONTENT);

    ThemeViewport viewport = layout.viewport();
    ThemeArea text = layout.area(ThemeSlots.TEXT);
    ThemeArea choices = layout.area(ThemeSlots.CHOICES);
    assertAll(
        () -> assertTrue(background(layout).y() >= viewport.windowTop()),
        () -> assertTrue(background(layout).bottom() <= viewport.windowBottom()),
        () -> assertTrue(choices.y() >= viewport.windowTop()),
        () -> assertTrue(choices.height() >= ChoiceListLayout.BUTTON_HEIGHT),
        () -> assertTrue(text.bottom() <= choices.y() || choices.bottom() <= text.y()));
  }

  @Test
  void bottomPanelGrowsUpwardsAndMovesThePortraitAlong() {
    ResolvedLayout small = fitDynamic(DialogStyle.TAVERN, SHORT_CONTENT);
    ResolvedLayout large = fitDynamic(DialogStyle.TAVERN, TALL_TEXT);

    ThemeArea smallPortrait = small.area(ThemeSlots.PORTRAIT);
    ThemeArea largePortrait = large.area(ThemeSlots.PORTRAIT);
    assertEquals(background(small).bottom(), background(large).bottom());
    assertTrue(background(large).y() < background(small).y());
    assertEquals(smallPortrait.height(), largePortrait.height());
    assertEquals(
        smallPortrait.y() - background(small).y(), largePortrait.y() - background(large).y());
  }

  @Test
  void centeredPanelGrowsInBothDirections() {
    ResolvedLayout small = fitDynamic(DialogStyle.STANDARD, SHORT_CONTENT);
    ResolvedLayout large = fitDynamic(DialogStyle.STANDARD, TALL_TEXT);

    assertTrue(background(large).y() < background(small).y());
    assertTrue(background(large).bottom() > background(small).bottom());
  }

  @Test
  void textWithoutButtonsNeedsNoRoomForChoices() {
    ResolvedLayout withButtons = fitDynamic(DialogStyle.ORNATE, SHORT_CONTENT);
    ResolvedLayout textOnly = fitDynamic(DialogStyle.ORNATE, new DialogContentSize(20, 0, 0));

    assertTrue(background(textOnly).height() < background(withButtons).height());
  }

  @Test
  void shortLabelsShareARowAndLongLabelsDoNot() {
    ResolvedLayout shortLabels =
        fitDynamic(DialogStyle.TAVERN, new DialogContentSize(20, 6, SHORT_LABEL));
    ResolvedLayout longLabels =
        fitDynamic(DialogStyle.TAVERN, new DialogContentSize(20, 6, LONG_LABEL));

    assertEquals(2, choiceList(shortLabels, 6).columns());
    assertEquals(1, choiceList(longLabels, 6).columns());
    assertTrue(choiceList(longLabels, 6).fits());
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void fixedPanelKeepsTheSizeOfTheTheme(DialogStyle style) {
    ThemeArea themePanel =
        background(baseLayout(ShippedThemeTestSupport.load(style.themeId())));

    for (int choiceCount : new int[] {0, 1, 40}) {
      ResolvedLayout layout =
          fit(style, FIXED, new DialogContentSize(2000, choiceCount, SHORT_LABEL));

      assertEquals(themePanel, background(layout), choiceCount + " choices");
    }
  }

  @Test
  void separateChoicesPanelDoesNotChangeAFixedTextPanelOfOwnHeight() {
    DialogPresentation fixed = sized(DialogSizing.FIXED, Optional.of(OWN_HEIGHT));

    ResolvedLayout oneChoice =
        fit(DialogStyle.LETTERBOX, fixed, new DialogContentSize(20, 1, SHORT_LABEL));
    ResolvedLayout manyChoices =
        fit(DialogStyle.LETTERBOX, fixed, new DialogContentSize(2000, 40, SHORT_LABEL));

    assertEquals(background(oneChoice), background(manyChoices));
    assertEquals(
        OWN_HEIGHT,
        background(manyChoices).bottom() - manyChoices.area(ThemeSlots.CHOICES_PANEL).y());
  }

  @Test
  void fixedPanelGivesUnusedChoiceRowsToTheText() {
    ResolvedLayout oneRow =
        fit(DialogStyle.TAVERN, FIXED, new DialogContentSize(200, 1, SHORT_LABEL));
    ResolvedLayout twoRows =
        fit(DialogStyle.TAVERN, FIXED, new DialogContentSize(200, 4, SHORT_LABEL));

    assertEquals(background(oneRow), background(twoRows));
    assertEquals(
        twoRows.area(ThemeSlots.TEXT).height()
            + ChoiceListLayout.BUTTON_HEIGHT
            + ChoiceListLayout.BUTTON_SPACING,
        oneRow.area(ThemeSlots.TEXT).height());
  }

  @Test
  void ownHeightIsExactForFixedPanelsAndALimitForDynamicOnes() {
    DialogPresentation dynamic = sized(DialogSizing.DYNAMIC, Optional.of(OWN_HEIGHT));
    DialogPresentation fixed = sized(DialogSizing.FIXED, Optional.of(OWN_HEIGHT));
    DialogContentSize endlessText = new DialogContentSize(2000, 2, SHORT_LABEL);

    assertEquals(
        OWN_HEIGHT, background(fit(DialogStyle.TAVERN, fixed, SHORT_CONTENT)).height());
    assertTrue(
        background(fit(DialogStyle.TAVERN, dynamic, SHORT_CONTENT)).height() < OWN_HEIGHT);
    assertEquals(
        OWN_HEIGHT, background(fit(DialogStyle.TAVERN, dynamic, endlessText)).height());
  }

  @Test
  void themeWithoutGrowthIsNotChanged() {
    ShippedThemeTestSupport.load(DialogStyle.STANDARD.themeId());
    Theme theme = BuiltinFallbackThemes.forLayout(BuiltinLayouts.DIALOG);
    ResolvedLayout layout = baseLayout(theme);

    assertEquals(
        layout,
        DialogLayoutFitter.fit(theme, layout, DialogPresentation.EMPTY, ENDLESS_CONTENT));
  }
}
