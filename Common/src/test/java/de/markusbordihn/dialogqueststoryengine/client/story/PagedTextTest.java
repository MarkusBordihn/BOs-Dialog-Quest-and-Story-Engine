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

package de.markusbordihn.dialogqueststoryengine.client.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PagedTextTest {

  private static final List<String> FIVE_LINES = List.of("one", "two", "three", "four", "five");

  private static PagedText revealed(List<String> lines, int visibleLines) {
    PagedText text = new PagedText();
    text.start(lines, visibleLines);
    text.advance();
    return text;
  }

  private static List<String> shownLines(PagedText text) {
    return text.animator().getRevealedLines();
  }

  @Test
  void firstAdvanceOnlyRevealsThePage() {
    PagedText text = new PagedText();
    text.start(FIVE_LINES, 2);

    assertFalse(text.isRevealed());
    assertTrue(text.advance());

    assertTrue(text.isRevealed());
    assertEquals(List.of("one", "two"), shownLines(text));
  }

  @Test
  void pagesEndWithTheRemainingLines() {
    PagedText text = revealed(FIVE_LINES, 2);

    text.advance();
    text.advance();
    text.advance();
    text.advance();

    assertEquals(List.of("five"), shownLines(text));
    assertFalse(text.hasNextPage());
    assertFalse(text.advance());
  }

  @Test
  void scrollingMovesSingleLinesAndStopsAtBothEnds() {
    PagedText text = revealed(FIVE_LINES, 2);

    text.scrollBy(1);
    assertEquals(List.of("two", "three"), shownLines(text));

    text.scrollBy(50);
    assertEquals(4, text.firstLine());

    text.scrollBy(-50);
    assertEquals(0, text.firstLine());
  }

  @Test
  void textThatFitsIsNotScrollable() {
    PagedText text = revealed(FIVE_LINES, 5);

    assertFalse(text.isScrollable());
    assertFalse(text.scrollBy(1));
    assertFalse(text.advance());
  }

  @Test
  void rewrappedTextKeepsItsPosition() {
    PagedText text = revealed(FIVE_LINES, 2);
    text.scrollBy(2);

    text.rewrap(FIVE_LINES, 1);
    assertEquals(List.of("three"), shownLines(text));

    text.rewrap(FIVE_LINES, 2);
    assertEquals(List.of("three", "four"), shownLines(text));
  }

  @Test
  void emptyTextIsRevealedAtOnce() {
    PagedText text = new PagedText();
    text.start(List.of(), 3);

    assertTrue(text.isRevealed());
    assertFalse(text.advance());
  }
}
