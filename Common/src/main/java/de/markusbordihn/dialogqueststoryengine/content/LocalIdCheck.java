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

package de.markusbordihn.dialogqueststoryengine.content;

import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;

public final class LocalIdCheck {

  private static final Pattern ALLOWED = Pattern.compile("[a-z0-9_.-]+");

  private LocalIdCheck() {}

  public static boolean reportInvalid(
      String localId,
      IssueSeverity severity,
      String path,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (ALLOWED.matcher(localId).matches()) {
      return false;
    }

    issues.add(
        ContentIssue.of(
            severity,
            IssueCode.INVALID_ID,
            contentType,
            id,
            filePath,
            path,
            Map.of("value", localId, "expected", ALLOWED.pattern())));
    return true;
  }

  public static void reportDuplicates(
      List<String> localIds,
      String listPath,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    localIds.stream()
        .distinct()
        .filter(localId -> localIds.indexOf(localId) != localIds.lastIndexOf(localId))
        .forEach(
            localId ->
                issues.add(
                    ContentIssue.of(
                        IssueCode.DUPLICATE_ID,
                        contentType,
                        id,
                        filePath,
                        listPath,
                        Map.of("value", localId))));
  }
}
