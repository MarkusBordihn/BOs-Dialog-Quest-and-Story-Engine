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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChoiceListLayoutTest {

  private static final ThemeArea WIDE_AREA = new ThemeArea(10, 100, 275, 56);
  private static final ThemeArea NARROW_AREA = new ThemeArea(10, 100, 130, 56);

  @Test
  void choicesThatFitUseTheFullWidth() {
    ChoiceListLayout layout = ChoiceListLayout.of(WIDE_AREA, 3);

    assertEquals(1, layout.columns());
    assertEquals(275, layout.buttonWidth());
    assertTrue(layout.fits());
  }

  @Test
  void moreChoicesThanRowsUseTwoColumns() {
    ChoiceListLayout layout = ChoiceListLayout.of(WIDE_AREA, 6);

    assertEquals(2, layout.columns());
    assertTrue(layout.fits());
    assertEquals(layout.buttonY(0, 0), layout.buttonY(1, 0));
    assertTrue(layout.buttonX(1) >= layout.buttonX(0) + layout.buttonWidth());
  }

  @Test
  void narrowAreaKeepsOneColumnAndScrolls() {
    ChoiceListLayout layout = ChoiceListLayout.of(NARROW_AREA, 5);

    assertEquals(1, layout.columns());
    assertFalse(layout.fits());
    assertEquals(2, layout.lastFirstRow());
    assertTrue(layout.isVisible(0, 0));
    assertFalse(layout.isVisible(4, 0));
    assertTrue(layout.isVisible(4, layout.lastFirstRow()));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 2, 3, 4, 7, 20})
  void visibleButtonsStayInsideTheArea(int choiceCount) {
    ChoiceListLayout layout = ChoiceListLayout.of(WIDE_AREA, choiceCount);
    for (int firstRow = 0; firstRow <= layout.lastFirstRow(); firstRow++) {
      for (int index = 0; index < choiceCount; index++) {
        if (!layout.isVisible(index, firstRow)) {
          continue;
        }

        int bottom = layout.buttonY(index, firstRow) + ChoiceListLayout.BUTTON_HEIGHT;
        assertTrue(layout.buttonY(index, firstRow) >= WIDE_AREA.y());
        assertTrue(bottom <= WIDE_AREA.bottom());
        assertTrue(layout.buttonX(index) + layout.buttonWidth() <= WIDE_AREA.right());
      }
    }
  }
}
