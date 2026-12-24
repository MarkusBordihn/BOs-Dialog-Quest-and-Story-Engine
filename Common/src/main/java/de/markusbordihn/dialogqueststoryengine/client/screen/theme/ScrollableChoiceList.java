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

package de.markusbordihn.dialogqueststoryengine.client.screen.theme;

import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.components.Button;
import net.minecraft.util.Mth;

public final class ScrollableChoiceList {

  public static final ScrollableChoiceList EMPTY =
      new ScrollableChoiceList(new ThemeArea(0, 0, 1, 1), List.of());

  private final ThemeArea area;
  private final ChoiceListLayout layout;
  private final List<Button> buttons;
  private final Optional<VerticalScrollbar> scrollbar;
  private int firstRow;

  public ScrollableChoiceList(ThemeArea area, List<Button> buttons) {
    ChoiceListLayout fullWidthLayout = ChoiceListLayout.of(area, buttons.size());
    this.area = area;
    this.layout =
        fullWidthLayout.fits()
            ? fullWidthLayout
            : ChoiceListLayout.of(VerticalScrollbar.areaBesideScrollbar(area), buttons.size());
    this.buttons = List.copyOf(buttons);
    this.scrollbar =
        this.layout.fits()
            ? Optional.empty()
            : Optional.of(
                new VerticalScrollbar(
                    area,
                    this.layout.visibleRows(),
                    this.layout.lastFirstRow(),
                    this::firstRow,
                    this::showRowsFrom));
    this.placeButtons();
  }

  public Optional<VerticalScrollbar> scrollbar() {
    return this.scrollbar;
  }

  public List<Button> buttons() {
    return this.buttons;
  }

  public int firstRow() {
    return this.firstRow;
  }

  public boolean scroll(int rows) {
    int previousFirstRow = this.firstRow;
    this.showRowsFrom(this.firstRow + rows);
    return this.firstRow != previousFirstRow;
  }

  public boolean isMouseOver(double mouseX, double mouseY) {
    return this.area.contains(mouseX, mouseY);
  }

  private void showRowsFrom(int row) {
    this.firstRow = Mth.clamp(row, 0, this.layout.lastFirstRow());
    this.placeButtons();
  }

  private void placeButtons() {
    for (int index = 0; index < this.buttons.size(); index++) {
      Button button = this.buttons.get(index);
      button.visible = this.layout.isVisible(index, this.firstRow);
      button.setWidth(this.layout.buttonWidth());
      button.setX(this.layout.buttonX(index));
      button.setY(this.layout.buttonY(index, this.firstRow));
    }
  }
}
