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
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public final class VerticalScrollbar {

  public static final int RESERVED_WIDTH = 9;

  private static final int WIDTH = 5;
  private static final int RIGHT_MARGIN = 1;
  private static final int MINIMUM_THUMB_HEIGHT = 6;
  private static final int TRACK_COLOR = 0x60000000;

  private final ThemeArea track;
  private final int thumbHeight;
  private final int lastPosition;
  private final IntSupplier position;
  private final IntConsumer positionSetter;

  public VerticalScrollbar(
      ThemeArea scrolledArea,
      int visibleCount,
      int lastPosition,
      IntSupplier position,
      IntConsumer positionSetter) {
    int trackX = scrolledArea.right() - RIGHT_MARGIN - WIDTH;
    int height = scrolledArea.height();
    int proportionalHeight = height * visibleCount / (visibleCount + lastPosition);
    this.track = new ThemeArea(trackX, scrolledArea.y(), WIDTH, height);
    this.thumbHeight = Math.min(height, Math.max(MINIMUM_THUMB_HEIGHT, proportionalHeight));
    this.lastPosition = lastPosition;
    this.position = position;
    this.positionSetter = positionSetter;
  }

  public static ThemeArea areaBesideScrollbar(ThemeArea area) {
    return new ThemeArea(
        area.x(), area.y(), Math.max(1, area.width() - RESERVED_WIDTH), area.height());
  }

  public boolean contains(double x, double y) {
    return this.track.contains(x, y);
  }

  public void moveThumbTo(double y) {
    int freeHeight = this.track.height() - this.thumbHeight;
    if (freeHeight == 0) {
      return;
    }

    double thumbTop = y - this.track.y() - this.thumbHeight / 2.0;
    int requestedPosition = (int) Math.round(thumbTop * this.lastPosition / freeHeight);
    this.positionSetter.accept(Mth.clamp(requestedPosition, 0, this.lastPosition));
  }

  public void render(GuiGraphics graphics, int thumbColor) {
    int left = this.track.x();
    int top = this.track.y();
    int right = this.track.right();
    int freeHeight = this.track.height() - this.thumbHeight;
    int thumbTop = top + freeHeight * this.position.getAsInt() / this.lastPosition;
    graphics.fill(left, top, right, this.track.bottom(), TRACK_COLOR);
    graphics.fill(left + 1, thumbTop, right - 1, thumbTop + this.thumbHeight, thumbColor);
  }
}
