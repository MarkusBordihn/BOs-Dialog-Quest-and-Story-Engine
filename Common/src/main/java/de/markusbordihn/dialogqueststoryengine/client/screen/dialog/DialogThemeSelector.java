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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.client.screen.theme.LayoutContentKind;
import de.markusbordihn.dialogqueststoryengine.client.screen.theme.LayoutScreenRegistry;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogStyle;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogThemeReference;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.theme.ThemeClientRegistry;
import java.util.Optional;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class DialogThemeSelector {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private DialogThemeSelector() {}

  public static Theme select(DialogPresentation presentation) {
    ResourceLocation themeId =
        presentation
            .theme()
            .map(DialogThemeReference::themeId)
            .orElseGet(() -> defaultStyle(presentation).themeId());
    Optional<Theme> requestedTheme =
        ThemeClientRegistry.get(themeId)
            .filter(
                theme ->
                    LayoutScreenRegistry.isCompatible(
                        theme.layoutId(), LayoutContentKind.DIALOG));
    if (requestedTheme.isEmpty()) {
      log.warn(
          "{} Dialog theme {} is not loaded or not made for dialogs.",
          Constants.LOG_PREFIX,
          themeId);
      return LayoutScreenRegistry.resolveTheme(
              DialogStyle.STANDARD.themeId(), LayoutContentKind.DIALOG)
          .withBackgroundTexture(MissingTextureAtlasSprite.getLocation());
    }

    Theme theme = requestedTheme.get();
    return presentation.background().map(theme::withBackgroundTexture).orElse(theme);
  }

  private static DialogStyle defaultStyle(DialogPresentation presentation) {
    return presentation.portrait().isPresent() ? DialogStyle.STANDARD : DialogStyle.PLAIN;
  }
}
