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

public record ChoiceListLayout(
    ThemeArea area, int choiceCount, int columns, int visibleRows, int buttonWidth) {

  public static final int BUTTON_HEIGHT = 16;
  public static final int BUTTON_SPACING = 4;

  private static final int ROW_HEIGHT = BUTTON_HEIGHT + BUTTON_SPACING;
  private static final int MINIMUM_COLUMN_WIDTH = 100;
  private static final int LABEL_PADDING = 4;

  public static ChoiceListLayout of(ThemeArea area, int choiceCount) {
    int visibleRows = rowsWithin(area.height());
    int halfWidth = halfWidth(area);
    if (choiceCount > visibleRows && halfWidth >= MINIMUM_COLUMN_WIDTH) {
      return new ChoiceListLayout(area, choiceCount, 2, visibleRows, halfWidth);
    }

    return new ChoiceListLayout(area, choiceCount, 1, visibleRows, area.width());
  }

  public static int neededHeight(
      ThemeArea area, int choiceCount, int widestLabel, int availableHeight) {
    int singleColumnHeight = heightOfRows(choiceCount);
    int halfWidth = halfWidth(area);
    if (choiceCount <= rowsWithin(area.height()) || halfWidth < MINIMUM_COLUMN_WIDTH) {
      return singleColumnHeight;
    }

    boolean labelsFitTwoColumns = widestLabel + 2 * LABEL_PADDING <= halfWidth;
    return labelsFitTwoColumns || singleColumnHeight > availableHeight
        ? heightOfRows((choiceCount + 1) / 2)
        : singleColumnHeight;
  }

  public static int wholeRowsHeight(int height, int choiceCount) {
    return choiceCount == 0 ? 0 : heightOfRows(rowsWithin(height));
  }

  private static int rowsWithin(int height) {
    return Math.max(1, (height + BUTTON_SPACING) / ROW_HEIGHT);
  }

  private static int heightOfRows(int rows) {
    return rows == 0 ? 0 : rows * ROW_HEIGHT - BUTTON_SPACING;
  }

  private static int halfWidth(ThemeArea area) {
    return (area.width() - BUTTON_SPACING) / 2;
  }

  public int rowCount() {
    return (this.choiceCount + this.columns - 1) / this.columns;
  }

  public int lastFirstRow() {
    return Math.max(0, this.rowCount() - this.visibleRows);
  }

  public boolean fits() {
    return this.lastFirstRow() == 0;
  }

  public boolean isVisible(int index, int firstRow) {
    int visibleRow = index / this.columns - firstRow;
    return visibleRow >= 0 && visibleRow < this.visibleRows;
  }

  public int buttonX(int index) {
    return this.area.x() + (index % this.columns) * (this.buttonWidth + BUTTON_SPACING);
  }

  public int buttonY(int index, int firstRow) {
    int shownRows = Math.min(this.rowCount(), this.visibleRows);
    int unusedHeight = this.area.height() - (shownRows * ROW_HEIGHT - BUTTON_SPACING);
    return this.area.y()
        + Math.max(0, unusedHeight / 2)
        + (index / this.columns - firstRow) * ROW_HEIGHT;
  }
}
