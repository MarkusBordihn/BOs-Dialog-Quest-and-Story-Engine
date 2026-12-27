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

package de.markusbordihn.dialogqueststoryengine.logic.action.types;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class CommandPermissionLevel {

  private static final String FIELD_PERMISSION_LEVEL = "permission_level";
  private static final String FIELD_PERMISSION = "permission";
  private static final int MAXIMUM_LEVEL = 4;

  private CommandPermissionLevel() {}

  static Optional<Integer> parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    String field = json.has(FIELD_PERMISSION_LEVEL) ? FIELD_PERMISSION_LEVEL : FIELD_PERMISSION;
    if (!json.has(field)) {
      return Optional.of(SecurityConfig.getDefaultCommandPermissionLevel());
    }

    JsonElement element = json.get(field);
    if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
      int level = element.getAsInt();
      if (level >= 0 && level <= MAXIMUM_LEVEL) {
        return Optional.of(level);
      }
    }

    issues.add(
        ContentIssue.of(
            IssueCode.INVALID_FIELD_TYPE,
            contentType,
            id,
            filePath,
            field,
            Map.of("value", element.toString(), "expected", "integer between 0 and 4")));
    return Optional.empty();
  }
}
