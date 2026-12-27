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

package de.markusbordihn.dialogqueststoryengine.data.issue;

import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

public record ContentIssue(
    IssueSeverity severity,
    IssueCode code,
    ContentType contentType,
    ResourceLocation id,
    String file,
    String field,
    Map<String, String> details) {

  public ContentIssue {
    details = Map.copyOf(details);
  }

  public static ContentIssue of(
      IssueCode code, ContentType contentType, ResourceLocation id, String file, String field) {
    return new ContentIssue(code.defaultSeverity(), code, contentType, id, file, field, Map.of());
  }

  public static ContentIssue of(
      IssueCode code,
      ContentType contentType,
      ResourceLocation id,
      String file,
      String field,
      Map<String, String> details) {
    return new ContentIssue(code.defaultSeverity(), code, contentType, id, file, field, details);
  }

  public static ContentIssue of(
      IssueSeverity severity,
      IssueCode code,
      ContentType contentType,
      ResourceLocation id,
      String file,
      String field,
      Map<String, String> details) {
    return new ContentIssue(severity, code, contentType, id, file, field, details);
  }

  public String describe() {
    String location = this.file == null || this.file.isEmpty() ? "[cross-reference]" : this.file;
    String fieldText = this.field == null ? "" : " @ " + this.field;
    String detailText = this.details.isEmpty() ? "" : " | " + new TreeMap<>(this.details);
    return "["
        + this.severity
        + "] "
        + this.code.name()
        + " | "
        + this.contentType
        + " "
        + this.id
        + " | "
        + location
        + fieldText
        + detailText;
  }
}
