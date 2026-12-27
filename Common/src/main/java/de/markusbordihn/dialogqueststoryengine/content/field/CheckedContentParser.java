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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

public final class CheckedContentParser {

  private CheckedContentParser() {}

  public static <T> ParseResult<T> parse(
      ContentType contentType,
      ResourceLocation contentId,
      String filePath,
      JsonObject jsonObject,
      Function<JsonObject, ParseResult<T>> parser) {
    List<ContentIssue> issues = new ArrayList<>();
    JsonObject lockedJson = jsonObject.deepCopy();
    boolean restrictionsKept =
        ContentFields.of(contentType)
            .keepsOrLocksRestrictions(
                lockedJson,
                "",
                new UnknownFieldReport(contentType, contentId, filePath, issues));

    ParseResult<T> result = parser.apply(lockedJson);
    issues.addAll(result.issues());
    return restrictionsKept && result.isSuccess()
        ? ParseResult.success(result.value().get(), issues)
        : ParseResult.failure(issues);
  }
}
