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

package de.markusbordihn.dialogqueststoryengine.client.screen.ui.components;

import de.markusbordihn.dialogqueststoryengine.client.screen.ui.Panel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.color.ColorPalette;
import net.minecraft.client.gui.GuiGraphics;

public class ScrollPanel extends Panel {

  private static final int SCROLL_BAR_WIDTH = 6;
  private static final int MINIMUM_HANDLE_HEIGHT = 15;

  private boolean draggingScrollBar;
  private double dragStartY;
  private int dragStartScroll;

  public ScrollPanel(int posX, int posY, int width, int height) {
    super(posX, posY, width, height);
  }

  protected int getScrollAreaY() {
    return this.getY();
  }

  protected int getScrollAreaHeight() {
    return this.height;
  }

  @Override
  protected void enableScissor(GuiGraphics graphics) {
    int x = this.getX();
    int y = this.getScrollAreaY();
    graphics.enableScissor(x, y, x + this.width, y + this.getScrollAreaHeight());
  }

  @Override
  protected void renderForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    int maxScroll = this.getMaxScrollY();
    if (maxScroll <= 0) {
      return;
    }
    ColorPalette palette = ColorPalette.current();
    int x = this.getX() + this.width - SCROLL_BAR_WIDTH;
    int y = this.getScrollAreaY();
    int trackHeight = this.getScrollAreaHeight();

    graphics.fill(x, y, x + SCROLL_BAR_WIDTH, y + trackHeight, palette.scrollTrack());

    int handleHeight = this.getHandleHeight(maxScroll);
    float scrollFraction = (float) this.scrollY / maxScroll;
    int handleY = y + (int) (scrollFraction * (trackHeight - handleHeight));

    graphics.fill(
        x + 1, handleY, x + SCROLL_BAR_WIDTH - 1, handleY + handleHeight, palette.scrollThumb());
  }

  @Override
  public boolean mouseClicked(double mouseX, double mouseY, int button) {
    if (button == 0 && this.isMouseOverScrollBar(mouseX, mouseY)) {
      this.draggingScrollBar = true;
      this.dragStartY = mouseY;
      this.dragStartScroll = this.scrollY;
      return true;
    }
    return super.mouseClicked(mouseX, mouseY, button);
  }

  @Override
  public boolean mouseDragged(
      double mouseX, double mouseY, int button, double dragX, double dragY) {
    if (this.draggingScrollBar) {
      int maxScroll = this.getMaxScrollY();
      if (maxScroll > 0) {
        double deltaY = mouseY - this.dragStartY;
        int handleTravel = this.getScrollAreaHeight() - this.getHandleHeight(maxScroll);
        this.setScrollY(this.dragStartScroll + (int) (deltaY * maxScroll / handleTravel));
      }
      return true;
    }
    return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
  }

  @Override
  public boolean mouseReleased(double mouseX, double mouseY, int button) {
    if (this.draggingScrollBar) {
      this.draggingScrollBar = false;
      return true;
    }
    return super.mouseReleased(mouseX, mouseY, button);
  }

  private int getHandleHeight(int maxScroll) {
    int trackHeight = this.getScrollAreaHeight();
    return Math.max(
        MINIMUM_HANDLE_HEIGHT,
        (int) ((float) trackHeight / (trackHeight + maxScroll) * trackHeight));
  }

  private boolean isMouseOverScrollBar(double mouseX, double mouseY) {
    if (this.getMaxScrollY() <= 0) {
      return false;
    }

    int barX = this.getX() + this.width - SCROLL_BAR_WIDTH;
    int barY = this.getScrollAreaY();
    return mouseX >= barX
        && mouseX < barX + SCROLL_BAR_WIDTH
        && mouseY >= barY
        && mouseY < barY + this.getScrollAreaHeight();
  }
}
