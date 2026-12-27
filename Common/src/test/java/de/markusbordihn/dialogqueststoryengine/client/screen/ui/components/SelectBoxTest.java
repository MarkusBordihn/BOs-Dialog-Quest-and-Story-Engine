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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SelectBoxTest {

  @ParameterizedTest(name = "box at {0} on a screen of {2}: {3}")
  @CsvSource({
    "50, 100, 240, 66",
    "124, 100, 240, 140",
    "125, 100, 240, 25",
    "200, 100, 240, 100",
    "60, 100, 150, 50",
    "10, 100, 90, 0"
  })
  void dropdownStaysOnTheScreen(int boxTop, int dropdownHeight, int screenHeight, int expectedTop) {
    assertEquals(expectedTop, SelectBox.dropdownTop(boxTop, 16, dropdownHeight, screenHeight));
  }

  @Test
  void newOptionsKeepTheSelectedValue() {
    SelectBox<String> selectBox =
        new SelectBox<>(0, 0, 100, 16, options("a", "b"), value -> {}, null, null);
    selectBox.selectByValue("b");

    selectBox.setOptions(options("b", "c"));
    assertEquals("b", selectBox.getSelectedValue());
    selectBox.setOptions(options("c"));
    assertNull(selectBox.getSelectedValue());
  }

  private static List<SelectOption<String>> options(String... values) {
    return Arrays.stream(values).map(value -> SelectOption.of(value, value)).toList();
  }
}
