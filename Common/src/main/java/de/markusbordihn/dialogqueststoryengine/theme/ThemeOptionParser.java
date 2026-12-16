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

package de.markusbordihn.dialogqueststoryengine.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeLayoutContract;
import de.markusbordihn.dialogqueststoryengine.data.theme.option.ThemeOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class ThemeOptionParser {

  private static final String FIELD_OPTIONS = "options";

  private ThemeOptionParser() {}

  static Map<String, Object> parseOptions(
      JsonObject jsonObject,
      ThemeLayoutContract contract,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Map<String, Object> options = new LinkedHashMap<>();
    if (!jsonObject.has(FIELD_OPTIONS)) {
      return options;
    }

    Optional<JsonObject> optionsJson =
        JsonFieldReader.readObject(
            jsonObject, FIELD_OPTIONS, ContentType.THEME, id, filePath, issues);
    if (optionsJson.isEmpty()) {
      return options;
    }

    for (Map.Entry<String, JsonElement> entry : optionsJson.get().entrySet()) {
      String key = entry.getKey();
      String path = FIELD_OPTIONS + "." + key;
      ThemeOption<?> option = contract.options().get(key);
      if (option == null) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_THEME_OPTION,
                ContentType.THEME,
                id,
                filePath,
                path,
                Map.of("key", key, "reason", "unknown option for this layout")));
        continue;
      }
      parseOptionValue(option, entry.getValue(), path, id, filePath, issues)
          .ifPresent(value -> options.put(key, value));
    }
    return options;
  }

  private static Optional<Object> parseOptionValue(
      ThemeOption<?> option,
      JsonElement element,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    switch (option.kind()) {
      case BOOLEAN -> {
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
          issues.add(invalidOption(id, filePath, path, "boolean"));
          return Optional.empty();
        }
        return Optional.of(element.getAsBoolean());
      }
      case ENUM -> {
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
          issues.add(invalidOption(id, filePath, path, "string"));
          return Optional.empty();
        }
        Optional<?> parsed = option.parse(element.getAsString());
        if (parsed.isEmpty()) {
          issues.add(
              ContentIssue.of(
                  IssueCode.INVALID_THEME_OPTION,
                  ContentType.THEME,
                  id,
                  filePath,
                  path,
                  Map.of("value", element.getAsString())));
          return Optional.empty();
        }
        return Optional.of(parsed.get());
      }
      default -> {
        return Optional.empty();
      }
    }
  }

  private static ContentIssue invalidOption(
      ResourceLocation id, String filePath, String path, String expected) {
    return ContentIssue.of(
        IssueCode.INVALID_THEME_OPTION,
        ContentType.THEME,
        id,
        filePath,
        path,
        Map.of("expected", expected));
  }
}
