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

import java.util.List;

public final class PagedText {

  private final TypewriterAnimator animator = new TypewriterAnimator();
  private List<String> lines = List.of();
  private int visibleLines = 1;
  private int firstLine;

  public TypewriterAnimator animator() {
    return this.animator;
  }

  public void start(List<String> lines, int visibleLines) {
    this.lines = List.copyOf(lines);
    this.visibleLines = visibleLines;
    this.typeLinesFrom(0);
  }

  public void rewrap(List<String> lines, int visibleLines) {
    if (this.lines.equals(lines) && this.visibleLines == visibleLines) {
      return;
    }

    this.lines = List.copyOf(lines);
    this.visibleLines = visibleLines;
    this.showLinesFrom(this.firstLine);
  }

  public int firstLine() {
    return this.firstLine;
  }

  public int lastFirstLine() {
    return Math.max(0, this.lines.size() - 1) / this.visibleLines * this.visibleLines;
  }

  public boolean isScrollable() {
    return this.lastFirstLine() > 0;
  }

  public boolean isRevealed() {
    return !this.animator.isPlaying();
  }

  public boolean hasNextPage() {
    return this.firstLine < this.lastFirstLine();
  }

  public boolean advance() {
    if (!this.isRevealed()) {
      this.animator.skip();
      return true;
    }

    if (!this.hasNextPage()) {
      return false;
    }

    this.typeLinesFrom(Math.min(this.firstLine + this.visibleLines, this.lastFirstLine()));
    return true;
  }

  public boolean previousPage() {
    return this.scrollBy(-this.visibleLines);
  }

  public boolean scrollBy(int lineCount) {
    if (!this.isScrollable()) {
      return false;
    }

    this.showLinesFrom(this.firstLine + lineCount);
    return true;
  }

  public void showLinesFrom(int line) {
    this.typeLinesFrom(Math.max(0, Math.min(line, this.lastFirstLine())));
    this.animator.skip();
  }

  private void typeLinesFrom(int line) {
    this.firstLine = line;
    this.animator.start(
        this.lines.subList(line, Math.min(line + this.visibleLines, this.lines.size())));
  }
}
