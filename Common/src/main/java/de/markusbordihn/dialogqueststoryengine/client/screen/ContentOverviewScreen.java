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

package de.markusbordihn.dialogqueststoryengine.client.screen;

import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.color.ColorPalette;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ColumnListPanel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextButton;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

abstract class ContentOverviewScreen<T> extends BaseScreen {

  private static final int BUTTON_WIDTH = 90;
  private static final int BUTTON_HEIGHT = 20;
  private static final int BUTTON_SPACING = 8;

  private ColumnListPanel<T> table;
  private TextButton runButton;
  private TextButton copyButton;
  private T copiedEntry;

  protected ContentOverviewScreen(List<BreadcrumbBar.Segment> ancestors, String label) {
    this.setBreadcrumb(ancestors, label);
  }

  protected abstract void addColumns(ColumnListPanel<T> table);

  protected abstract List<T> entries();

  protected abstract ResourceLocation idOf(T entry);

  protected abstract List<String> cellsOf(T entry);

  protected abstract String runButtonKey();

  protected abstract void run(T entry);

  @Override
  public void onScreenInit(int screenWidth, int screenHeight) {
    this.setSizeCentered(400, 260);
    this.refreshWidgets();
  }

  @Override
  protected void addWidgets() {
    int tableHeight = this.getInnerHeight() - BUTTON_HEIGHT - 4;
    this.table = new ColumnListPanel<>(0, 0, this.getInnerWidth(), tableHeight);
    this.addColumns(this.table);
    this.table.setEntryHeight(20);
    this.table.setEntryRenderer(this::renderEntry);
    this.table.setEntryName(entry -> this.idOf(entry).toString());
    this.table.setSearchable(entry -> String.join(" ", this.cellsOf(entry)));
    this.table.setItems(this.entries());
    this.addWidget(this.table);

    int row = tableHeight + 4;
    this.runButton =
        new TextButton(
            0,
            row,
            BUTTON_WIDTH,
            BUTTON_HEIGHT,
            this.runButtonKey(),
            button -> this.run(this.table.getSelected()));
    this.addWidget(this.runButton);
    this.copyButton =
        new TextButton(
            BUTTON_WIDTH + BUTTON_SPACING,
            row,
            BUTTON_WIDTH,
            BUTTON_HEIGHT,
            "button.copy_id",
            button -> this.copyId(this.table.getSelected()));
    this.addWidget(this.copyButton);
    this.updateButtons();
  }

  @Override
  public void tick() {
    super.tick();
    this.updateButtons();
  }

  private void updateButtons() {
    T selectedEntry = this.table.getSelected();
    this.runButton.setActive(selectedEntry != null);
    this.copyButton.setActive(selectedEntry != null);
    this.copyButton.setLabel(
        selectedEntry != null && selectedEntry.equals(this.copiedEntry)
            ? "button.copied"
            : "button.copy_id");
  }

  private void copyId(T entry) {
    Minecraft.getInstance().keyboardHandler.setClipboard(this.idOf(entry).toString());
    this.copiedEntry = entry;
    this.updateButtons();
  }

  private void renderEntry(
      GuiGraphics graphics,
      Font font,
      T entry,
      int index,
      int x,
      int y,
      int width,
      int height,
      ColorPalette palette,
      int[] columnOffsets) {
    List<String> cells = this.cellsOf(entry);
    for (int column = 0; column < cells.size(); column++) {
      ScaledText.draw(
          graphics,
          font,
          cells.get(column),
          x + columnOffsets[column],
          y + 3,
          column == 0 ? palette.onSurface() : palette.onSurfaceLow(),
          ScaledText.SCALE_SMALL);
    }
  }
}
