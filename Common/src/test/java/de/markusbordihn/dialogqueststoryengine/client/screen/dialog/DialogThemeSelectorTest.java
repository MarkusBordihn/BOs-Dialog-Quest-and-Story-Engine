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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.client.screen.theme.BuiltinLayoutScreens;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogStyle;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogThemeReference;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.theme.ShippedThemeTestSupport;
import de.markusbordihn.dialogqueststoryengine.theme.ThemeClientRegistry;
import java.util.Optional;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class DialogThemeSelectorTest {

  private static final ResourceLocation CUSTOM_THEME_ID =
      new ResourceLocation("dqse_example", "portrait_duo_dialog");
  private static final ResourceLocation HOLOPAD_THEME_ID =
      new ResourceLocation("dqse_example", "amber_holopad");
  private static final ResourceLocation MISSING_THEME_ID = new ResourceLocation("test", "missing");
  private static final ResourceLocation BACKGROUND = new ResourceLocation("test", "own.png");
  private static final ResourceLocation PORTRAIT = new ResourceLocation("test", "portrait.png");

  @BeforeEach
  void loadShippedThemes() {
    BuiltinLayoutScreens.register();
    ThemeClientRegistry.clear();
    for (DialogStyle style : DialogStyle.values()) {
      ThemeClientRegistry.put(ShippedThemeTestSupport.load(style.themeId()));
    }
    ThemeClientRegistry.put(ShippedThemeTestSupport.load(CUSTOM_THEME_ID));
    ThemeClientRegistry.put(ShippedThemeTestSupport.load(HOLOPAD_THEME_ID));
  }

  @AfterEach
  void clearThemes() {
    ThemeClientRegistry.clear();
  }

  private static Theme selectCustom(ResourceLocation themeId) {
    return DialogThemeSelector.select(
        DialogPresentation.themed(DialogThemeReference.custom(themeId)));
  }

  private static Theme selectWithOwnBackground(DialogThemeReference themeReference) {
    return DialogThemeSelector.select(
        DialogPresentation.themed(themeReference)
            .withDefaults(
                new DialogPresentation(
                    Optional.empty(),
                    Optional.of(BACKGROUND),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty())));
  }

  private static ResourceLocation backgroundTexture(Theme theme) {
    return theme.sprites().get(ThemeSlots.BACKGROUND).texture();
  }

  @Test
  void dialogWithoutThemeAndPortraitUsesThePlainStyle() {
    Theme theme = DialogThemeSelector.select(DialogPresentation.EMPTY);

    assertEquals(DialogStyle.PLAIN.themeId(), theme.id());
  }

  @Test
  void dialogWithPortraitButWithoutThemeUsesTheStandardStyle() {
    DialogPresentation portraitOnly =
        new DialogPresentation(
            Optional.empty(),
            Optional.empty(),
            Optional.of(PORTRAIT),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());

    Theme theme = DialogThemeSelector.select(portraitOnly);

    assertEquals(DialogStyle.STANDARD.themeId(), theme.id());
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void everyStyleSelectsItsOwnTheme(DialogStyle style) {
    Theme theme =
        DialogThemeSelector.select(
            DialogPresentation.themed(DialogThemeReference.standard(style)));

    assertEquals(style.themeId(), theme.id());
  }

  @Test
  void customThemeIsUsedByItsResourceLocation() {
    assertEquals(CUSTOM_THEME_ID, selectCustom(CUSTOM_THEME_ID).id());
  }

  @Test
  void missingCustomThemeShowsTheMissingTexture() {
    Theme theme = selectCustom(MISSING_THEME_ID);

    assertEquals(MissingTextureAtlasSprite.getLocation(), backgroundTexture(theme));
  }

  @Test
  void holopadThemeIsNotUsedForADialog() {
    Theme theme = selectCustom(HOLOPAD_THEME_ID);

    assertEquals(MissingTextureAtlasSprite.getLocation(), backgroundTexture(theme));
  }

  @Test
  void customBackgroundReplacesOnlyTheTexture() {
    Theme theme =
        selectWithOwnBackground(DialogThemeReference.standard(DialogStyle.TAVERN));

    assertEquals(DialogStyle.TAVERN.themeId(), theme.id());
    assertEquals(BACKGROUND, backgroundTexture(theme));
  }

  @Test
  void customBackgroundDoesNotHideAMissingTheme() {
    Theme theme = selectWithOwnBackground(DialogThemeReference.custom(MISSING_THEME_ID));

    assertEquals(MissingTextureAtlasSprite.getLocation(), backgroundTexture(theme));
  }
}
