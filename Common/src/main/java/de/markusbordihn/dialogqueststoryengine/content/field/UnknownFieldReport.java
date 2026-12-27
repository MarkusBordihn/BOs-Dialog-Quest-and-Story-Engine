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

import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

record UnknownFieldReport(
    ContentType contentType,
    ResourceLocation contentId,
    String filePath,
    List<ContentIssue> issues) {

  private static final Set<String> FIELDS_OF_LATER_VERSIONS =
      Set.of("repeat", "auto_start", "optional");

  void add(IssueSeverity severity, String fieldPath, String field, Optional<String> suggestion) {
    Map<String, String> details = new LinkedHashMap<>();
    suggestion.ifPresent(knownField -> details.put("suggestion", knownField));
    if (FIELDS_OF_LATER_VERSIONS.contains(field)) {
      details.put("reason", "not supported in this version");
    }
    this.issues.add(
        ContentIssue.of(
            severity,
            IssueCode.UNKNOWN_FIELD,
            this.contentType,
            this.contentId,
            this.filePath,
            fieldPath,
            details));
  }
}
