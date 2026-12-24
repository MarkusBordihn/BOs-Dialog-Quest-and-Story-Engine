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

package de.markusbordihn.dialogqueststoryengine.theme;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogStyle;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSprite;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ShippedThemeLoadTest {

  private static void assertSpriteTexturesExist(Theme theme) throws IOException {
    for (ThemeSprite sprite : theme.sprites().values()) {
      ResourceLocation texture = sprite.texture();
      String path = "assets/" + texture.getNamespace() + "/" + texture.getPath();
      try (InputStream stream = ShippedThemeTestSupport.open(path)) {
        BufferedImage image = ImageIO.read(stream);
        assertEquals(sprite.textureWidth(), image.getWidth(), path);
        assertEquals(sprite.textureHeight(), image.getHeight(), path);
      }
    }
  }

  private static void assertAreasInsideTheme(Theme theme) {
    theme
        .areas()
        .forEach(
            (slot, area) ->
                assertTrue(
                    area.x() >= 0
                        && area.y() >= 0
                        && area.right() <= theme.logicalWidth()
                        && area.bottom() <= theme.logicalHeight(),
                    () -> theme.id() + " area " + slot + " is outside: " + area));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "dialog_quest_and_story_engine:default_holopad",
        "dialog_quest_and_story_engine:default_journal_book",
        "dialog_quest_and_story_engine:default_journal_panel",
        "dialog_quest_and_story_engine:default_quest_flow",
        "dialog_quest_and_story_engine:default_reward_claim",
        "dqse_example:builtin_holopad",
        "dqse_example:amber_holopad"
      })
  void shippedThemeLoadsWithoutIssues(String themeId) {
    assertDoesNotThrow(() -> ShippedThemeTestSupport.load(new ResourceLocation(themeId)));
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void everyDialogStyleHasItsThemeAndTextures(DialogStyle style) throws IOException {
    Theme theme = ShippedThemeTestSupport.load(style.themeId());

    assertSpriteTexturesExist(theme);
    assertAreasInsideTheme(theme);
    assertTrue(theme.sprites().containsKey(ThemeSlots.BACKGROUND));
  }

  @Test
  void exampleDialogThemeUsesExistingTextures() throws IOException {
    Theme theme =
        ShippedThemeTestSupport.load(
            new ResourceLocation("dqse_example", "portrait_duo_dialog"));

    assertSpriteTexturesExist(theme);
    assertAreasInsideTheme(theme);
  }

  @ParameterizedTest
  @EnumSource(DialogStyle.class)
  void textAndChoicesOfADialogStyleDoNotOverlap(DialogStyle style) {
    Theme theme = ShippedThemeTestSupport.load(style.themeId());
    ThemeArea text = theme.areas().get(ThemeSlots.TEXT);
    ThemeArea choices = theme.areas().get(ThemeSlots.CHOICES);

    boolean separated = text.bottom() <= choices.y() || choices.bottom() <= text.y();
    assertTrue(separated, () -> theme.id() + " text " + text + " choices " + choices);
  }
}
