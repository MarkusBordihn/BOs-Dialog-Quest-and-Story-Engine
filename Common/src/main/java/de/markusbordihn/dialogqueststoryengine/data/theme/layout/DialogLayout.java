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

package de.markusbordihn.dialogqueststoryengine.data.theme.layout;

import de.markusbordihn.dialogqueststoryengine.data.theme.ResolvedLayout;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeColors;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSprite;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeTextAlignment;
import de.markusbordihn.dialogqueststoryengine.data.theme.option.ThemeOptions;
import java.util.Optional;

public record DialogLayout(ResolvedLayout base) {

  public ThemeArea text() {
    return this.base.area(ThemeSlots.TEXT);
  }

  public ThemeArea choices() {
    return this.base.area(ThemeSlots.CHOICES);
  }

  public ThemeArea speaker() {
    return this.base
        .optionalArea(ThemeSlots.SPEAKER)
        .orElseGet(() -> this.base.area(ThemeSlots.TEXT));
  }

  public Optional<ThemeArea> portrait() {
    return this.base.optionalArea(ThemeSlots.PORTRAIT);
  }

  public Optional<ThemeArea> portraitFrameArea() {
    return this.base.optionalArea(ThemeSlots.PORTRAIT_FRAME);
  }

  public Optional<ThemeSprite> portraitFrame() {
    return this.base.sprite(ThemeSlots.PORTRAIT_FRAME);
  }

  public Optional<ThemeArea> scene() {
    return this.base.optionalArea(ThemeSlots.SCENE);
  }

  public ThemeArea backgroundArea() {
    return this.base
        .optionalArea(ThemeSlots.BACKGROUND)
        .orElseGet(() -> this.base.viewport().logicalArea());
  }

  public Optional<ThemeSprite> background() {
    return this.base.sprite(ThemeSlots.BACKGROUND);
  }

  public Optional<ThemeArea> textPanelArea() {
    return this.base.optionalArea(ThemeSlots.TEXT_PANEL);
  }

  public Optional<ThemeSprite> textPanel() {
    return this.base.sprite(ThemeSlots.TEXT_PANEL);
  }

  public Optional<ThemeArea> choicesPanelArea() {
    return this.base.optionalArea(ThemeSlots.CHOICES_PANEL);
  }

  public Optional<ThemeSprite> choicesPanel() {
    return this.base.sprite(ThemeSlots.CHOICES_PANEL);
  }

  public Optional<ThemeSprite> frame() {
    return this.base.sprite(ThemeSlots.FRAME);
  }

  public int accentColor() {
    return this.base.color(ThemeColors.ACCENT);
  }

  public int textColor() {
    return this.base.color(ThemeColors.ON_SURFACE);
  }

  public ThemeTextAlignment speakerAlignment() {
    return this.base.optionOr(ThemeOptions.SPEAKER_ALIGNMENT, ThemeTextAlignment.LEFT);
  }

  public boolean showCloseButton() {
    return this.base.optionOr(ThemeOptions.SHOW_CLOSE_BUTTON, Boolean.TRUE);
  }
}
