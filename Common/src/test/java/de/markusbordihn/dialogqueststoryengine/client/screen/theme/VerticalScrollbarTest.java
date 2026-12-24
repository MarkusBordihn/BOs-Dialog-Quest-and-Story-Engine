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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class VerticalScrollbarTest {

  private static final ThemeArea AREA = new ThemeArea(10, 100, 200, 60);
  private static final int LAST_POSITION = 8;

  private final AtomicInteger position = new AtomicInteger();
  private final VerticalScrollbar scrollbar =
      new VerticalScrollbar(AREA, 4, LAST_POSITION, this.position::get, this.position::set);

  @Test
  void draggingReachesBothEnds() {
    this.scrollbar.moveThumbTo(AREA.bottom() + 50);
    assertEquals(LAST_POSITION, this.position.get());

    this.scrollbar.moveThumbTo(AREA.y() - 50);
    assertEquals(0, this.position.get());
  }

  @Test
  void middleOfTheTrackIsTheMiddlePosition() {
    this.scrollbar.moveThumbTo(AREA.y() + AREA.height() / 2.0);

    assertEquals(LAST_POSITION / 2, this.position.get());
  }

  @Test
  void contentBesideTheScrollbarDoesNotTouchIt() {
    ThemeArea content = VerticalScrollbar.areaBesideScrollbar(AREA);

    assertFalse(this.scrollbar.contains(content.right(), AREA.y()));
    assertTrue(this.scrollbar.contains(AREA.right() - 3, AREA.y()));
  }
}
