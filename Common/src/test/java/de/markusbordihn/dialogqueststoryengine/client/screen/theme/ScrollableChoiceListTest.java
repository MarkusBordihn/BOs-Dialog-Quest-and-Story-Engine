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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class ScrollableChoiceListTest {

  private static final int MORE_ROWS_THAN_EXIST = 100;

  private static ScrollableChoiceList longList() {
    List<Button> buttons =
        IntStream.range(0, 20)
            .mapToObj(
                index -> Button.builder(Component.literal("Choice " + index), press -> {}).build())
            .toList();
    return new ScrollableChoiceList(new ThemeArea(0, 0, 200, 40), buttons);
  }

  @Test
  void scrollReportsOnlyRealMovement() {
    ScrollableChoiceList choiceList = longList();

    assertFalse(choiceList.scroll(-1));
    assertTrue(choiceList.scroll(MORE_ROWS_THAN_EXIST));
    assertFalse(choiceList.scroll(1));
  }

  @Test
  void lastButtonIsVisibleAtTheEnd() {
    ScrollableChoiceList choiceList = longList();

    choiceList.scroll(MORE_ROWS_THAN_EXIST);

    assertFalse(choiceList.buttons().get(0).visible);
    assertTrue(choiceList.buttons().get(19).visible);
  }
}
