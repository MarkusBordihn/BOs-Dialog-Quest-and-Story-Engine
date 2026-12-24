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

import de.markusbordihn.dialogqueststoryengine.client.screen.theme.ChoiceListLayout;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogSizing;
import de.markusbordihn.dialogqueststoryengine.data.theme.ResolvedLayout;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeGrowth;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeViewport;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.util.Mth;

final class DialogLayoutFitter {

  private static final Set<String> AREAS_OF_CONSTANT_SIZE =
      Set.of(ThemeSlots.SPEAKER, ThemeSlots.PORTRAIT, ThemeSlots.PORTRAIT_FRAME);

  private DialogLayoutFitter() {}

  static ResolvedLayout fit(
      Theme theme,
      ResolvedLayout layout,
      DialogPresentation presentation,
      DialogContentSize content) {
    ThemeArea text = layout.area(ThemeSlots.TEXT);
    ThemeArea choices = layout.area(ThemeSlots.CHOICES);
    boolean isStacked = text.bottom() <= choices.y() || choices.bottom() <= text.y();
    if (theme.growth() == ThemeGrowth.NONE || !isStacked) {
      return layout;
    }

    Map<String, ThemeArea> movingAreas = new HashMap<>(layout.areas());
    movingAreas.remove(ThemeSlots.SCENE);
    movingAreas.putIfAbsent(ThemeSlots.BACKGROUND, layout.viewport().logicalArea());
    ThemeArea block = boundsOf(movingAreas.values());

    int baseHeight = text.height() + choices.height();
    boolean isFixed = presentation.sizing().orElse(DialogSizing.DYNAMIC) == DialogSizing.FIXED;
    int largestGrowth =
        largestGrowth(theme, presentation, isFixed, panelHeight(movingAreas), block, layout);
    int maximumHeight = baseHeight + largestGrowth;
    boolean isTextPanelFixed = isFixed && movingAreas.containsKey(ThemeSlots.CHOICES_PANEL);
    int shortestTextHeight = text.height() + (isTextPanelFixed ? Math.max(0, largestGrowth) : 0);

    int choicesHeight =
        Math.max(1, choicesHeight(shortestTextHeight, choices, content, maximumHeight));
    int longestTextHeight = isTextPanelFixed ? shortestTextHeight : maximumHeight - choicesHeight;
    int wantedTextHeight = isFixed ? longestTextHeight : content.textHeight();
    int textHeight =
        Math.max(shortestTextHeight, Math.min(wantedTextHeight, longestTextHeight));

    VerticalStretch stretch =
        new VerticalStretch(
            text.bottom(),
            textHeight - text.height(),
            choices.bottom(),
            choicesHeight - choices.height());
    int offset = offset(theme.growth(), block, stretch, layout.viewport());
    Map<String, ThemeArea> fittedAreas = new HashMap<>(layout.areas());
    movingAreas.forEach(
        (name, area) ->
            fittedAreas.put(
                name,
                AREAS_OF_CONSTANT_SIZE.contains(name)
                    ? stretch.move(area, offset)
                    : stretch.resize(area, offset)));
    return layout.withAreas(fittedAreas);
  }

  private static int largestGrowth(
      Theme theme,
      DialogPresentation presentation,
      boolean isFixed,
      int panelHeight,
      ThemeArea block,
      ResolvedLayout layout) {
    int windowTop = layout.viewport().windowTop();
    int windowBottom = layout.viewport().windowBottom();
    int windowGrowth =
        switch (theme.growth()) {
          case NONE -> 0;
          case UP -> block.y() - windowTop;
          case DOWN -> windowBottom - block.bottom();
          case BOTH -> windowBottom - windowTop - block.height();
        };
    int availableGrowth =
        Math.min(
            Math.max(0, windowGrowth),
            theme.maximumHeight().orElse(Integer.MAX_VALUE) - panelHeight);
    return presentation
        .height()
        .map(height -> Math.min(availableGrowth, height - panelHeight))
        .orElse(isFixed ? 0 : availableGrowth);
  }

  private static int choicesHeight(
      int shortestTextHeight, ThemeArea choices, DialogContentSize content, int maximumHeight) {
    int heightBesideShortestText = maximumHeight - shortestTextHeight;
    int neededHeight =
        ChoiceListLayout.neededHeight(
            choices,
            content.choiceCount(),
            content.widestChoiceLabel(),
            heightBesideShortestText);
    int heightBesideWholeText =
        maximumHeight - Math.max(shortestTextHeight, content.textHeight());
    int guaranteedHeight = Math.min(choices.height(), heightBesideShortestText);
    return ChoiceListLayout.wholeRowsHeight(
        Math.min(neededHeight, Math.max(guaranteedHeight, heightBesideWholeText)),
        content.choiceCount());
  }

  private static int offset(
      ThemeGrowth growth, ThemeArea block, VerticalStretch stretch, ThemeViewport viewport) {
    int growthBelow = stretch.moved(block.bottom()) - block.bottom();
    return switch (growth) {
      case NONE, DOWN -> 0;
      case UP -> -growthBelow;
      case BOTH ->
          Mth.clamp(
              -growthBelow / 2,
              viewport.windowTop() - block.y(),
              Math.max(
                  viewport.windowTop() - block.y(),
                  viewport.windowBottom() - block.bottom() - growthBelow));
    };
  }

  private static int panelHeight(Map<String, ThemeArea> areas) {
    List<ThemeArea> panels =
        Stream.of(ThemeSlots.BACKGROUND, ThemeSlots.CHOICES_PANEL)
            .map(areas::get)
            .filter(Objects::nonNull)
            .toList();
    return boundsOf(panels).height();
  }

  private static ThemeArea boundsOf(Collection<ThemeArea> areas) {
    int left = areas.stream().mapToInt(ThemeArea::x).min().orElseThrow();
    int top = areas.stream().mapToInt(ThemeArea::y).min().orElseThrow();
    int right = areas.stream().mapToInt(ThemeArea::right).max().orElseThrow();
    int bottom = areas.stream().mapToInt(ThemeArea::bottom).max().orElseThrow();
    return new ThemeArea(left, top, right - left, bottom - top);
  }

  private record VerticalStretch(
      int textBottom, int addedTextHeight, int choicesBottom, int addedChoicesHeight) {

    private int moved(int y) {
      return y
          + (y >= this.textBottom ? this.addedTextHeight : 0)
          + (y >= this.choicesBottom ? this.addedChoicesHeight : 0);
    }

    private ThemeArea move(ThemeArea area, int offset) {
      return new ThemeArea(
          area.x(), this.moved(area.y()) + offset, area.width(), area.height());
    }

    private ThemeArea resize(ThemeArea area, int offset) {
      int top = this.moved(area.y());
      return new ThemeArea(
          area.x(), top + offset, area.width(), this.moved(area.bottom()) - top);
    }
  }
}
