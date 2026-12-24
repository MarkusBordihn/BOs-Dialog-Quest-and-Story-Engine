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

package de.markusbordihn.dialogqueststoryengine.data.theme;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public record Theme(
    UUID uuid,
    ResourceLocation id,
    int schema,
    ResourceLocation layoutId,
    int logicalWidth,
    int logicalHeight,
    ThemeScaleLimits scaleLimits,
    ThemeAnchor anchor,
    Map<String, ThemeArea> areas,
    Map<String, ThemeSprite> sprites,
    Map<String, Integer> colors,
    Map<String, Object> options,
    ThemeGrowth growth,
    Optional<Integer> maximumHeight) {

  public Theme {
    areas = Map.copyOf(areas);
    sprites = Map.copyOf(sprites);
    colors = Map.copyOf(colors);
    options = Map.copyOf(options);
  }

  public Theme(
      UUID uuid,
      ResourceLocation id,
      int schema,
      ResourceLocation layoutId,
      int logicalWidth,
      int logicalHeight,
      ThemeScaleLimits scaleLimits,
      ThemeAnchor anchor,
      Map<String, ThemeArea> areas) {
    this(
        uuid,
        id,
        schema,
        layoutId,
        logicalWidth,
        logicalHeight,
        scaleLimits,
        anchor,
        areas,
        Map.of(),
        Map.of(),
        Map.of(),
        ThemeGrowth.NONE,
        Optional.empty());
  }

  public Theme withBackgroundTexture(ResourceLocation texture) {
    Map<String, ThemeSprite> changedSprites = new HashMap<>(this.sprites);
    ThemeSprite background = this.sprites.get(ThemeSlots.BACKGROUND);
    changedSprites.put(
        ThemeSlots.BACKGROUND,
        background != null
            ? background.withTexture(texture)
            : ThemeSprite.wholeTexture(texture, this.logicalWidth, this.logicalHeight));
    return new Theme(
        this.uuid,
        this.id,
        this.schema,
        this.layoutId,
        this.logicalWidth,
        this.logicalHeight,
        this.scaleLimits,
        this.anchor,
        this.areas,
        changedSprites,
        this.colors,
        this.options,
        this.growth,
        this.maximumHeight);
  }
}
