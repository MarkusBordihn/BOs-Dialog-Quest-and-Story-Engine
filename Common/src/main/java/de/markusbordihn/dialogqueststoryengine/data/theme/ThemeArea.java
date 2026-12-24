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

public record ThemeArea(int x, int y, int width, int height) {

  public ThemeArea {
    if (width <= 0) {
      throw new IllegalArgumentException("ThemeArea width must be > 0, got: " + width);
    }

    if (height <= 0) {
      throw new IllegalArgumentException("ThemeArea height must be > 0, got: " + height);
    }
  }

  public int right() {
    return this.x + this.width;
  }

  public int bottom() {
    return this.y + this.height;
  }

  public boolean contains(double pointX, double pointY) {
    return pointX >= this.x
        && pointX < this.right()
        && pointY >= this.y
        && pointY < this.bottom();
  }
}
