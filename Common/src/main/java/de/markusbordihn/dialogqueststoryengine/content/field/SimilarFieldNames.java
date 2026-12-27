/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.content.field;

import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;

final class SimilarFieldNames {

  private static final int MINIMUM_SHARED_START = 4;

  private SimilarFieldNames() {}

  static Optional<String> closest(String unknownField, Collection<String> knownFields) {
    String unknown = compact(unknownField);
    return knownFields.stream()
        .filter(knownField -> isSimilar(unknown, compact(knownField)))
        .min(
            Comparator.<String>comparingInt(
                    knownField -> typingErrors(unknown, compact(knownField)))
                .thenComparing(Comparator.naturalOrder()));
  }

  static boolean isMisspelling(String unknownField, String knownField) {
    return isMisspellingOfCompact(compact(unknownField), compact(knownField));
  }

  private static boolean isSimilar(String unknown, String known) {
    if (isMisspellingOfCompact(unknown, known)) {
      return true;
    }

    int sharedStart = sharedStartLength(unknown, known);
    boolean oneContainsTheOther = sharedStart == Math.min(unknown.length(), known.length());
    return sharedStart >= MINIMUM_SHARED_START
        && (oneContainsTheOther
            || (sharedStart > MINIMUM_SHARED_START && sharedStart * 2 >= known.length()));
  }

  private static boolean isMisspellingOfCompact(String unknown, String known) {
    return typingErrors(unknown, known) <= toleratedTypingErrors(known.length());
  }

  private static int toleratedTypingErrors(int nameLength) {
    if (nameLength <= 2) {
      return 0;
    }

    if (nameLength <= 5) {
      return 1;
    }

    return nameLength <= 8 ? 2 : 3;
  }

  private static String compact(String field) {
    return field.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  private static int sharedStartLength(String first, String second) {
    int length = 0;
    while (length < Math.min(first.length(), second.length())
        && first.charAt(length) == second.charAt(length)) {
      length++;
    }
    return length;
  }

  private static int typingErrors(String first, String second) {
    int[][] distances = new int[first.length() + 1][second.length() + 1];
    for (int i = 0; i <= first.length(); i++) {
      distances[i][0] = i;
    }
    for (int j = 0; j <= second.length(); j++) {
      distances[0][j] = j;
    }

    for (int i = 1; i <= first.length(); i++) {
      for (int j = 1; j <= second.length(); j++) {
        int replacementCost = first.charAt(i - 1) == second.charAt(j - 1) ? 0 : 1;
        distances[i][j] =
            Math.min(
                Math.min(distances[i - 1][j], distances[i][j - 1]) + 1,
                distances[i - 1][j - 1] + replacementCost);
        boolean swappedLetters =
            i > 1
                && j > 1
                && first.charAt(i - 1) == second.charAt(j - 2)
                && first.charAt(i - 2) == second.charAt(j - 1);
        if (swappedLetters) {
          distances[i][j] = Math.min(distances[i][j], distances[i - 2][j - 2] + 1);
        }
      }
    }
    return distances[first.length()][second.length()];
  }
}
