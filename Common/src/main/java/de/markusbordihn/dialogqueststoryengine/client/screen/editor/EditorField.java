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

package de.markusbordihn.dialogqueststoryengine.client.screen.editor;

public record EditorField(
    String labelKey,
    String suggestion,
    int maxLength,
    ReferenceSource reference,
    boolean isRequired) {

  private static final int ID_MAX_LENGTH = 200;

  static EditorField id(String labelKey, String suggestion) {
    return new EditorField(labelKey, suggestion, ID_MAX_LENGTH, ReferenceSource.NONE, true);
  }

  static EditorField reference(String labelKey, ReferenceSource reference) {
    return new EditorField(labelKey, "", ID_MAX_LENGTH, reference, true);
  }

  static EditorField text(String labelKey, String suggestion, int maxLength) {
    return new EditorField(labelKey, suggestion, maxLength, ReferenceSource.NONE, true);
  }

  static EditorField optionalText(String labelKey, String suggestion, int maxLength) {
    return new EditorField(labelKey, suggestion, maxLength, ReferenceSource.NONE, false);
  }
}
