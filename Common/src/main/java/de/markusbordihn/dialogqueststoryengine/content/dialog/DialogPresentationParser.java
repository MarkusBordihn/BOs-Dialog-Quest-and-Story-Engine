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

package de.markusbordihn.dialogqueststoryengine.content.dialog;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogMood;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogSizing;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogStyle;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogThemeReference;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class DialogPresentationParser {

  static final String FIELD_PRESENTATION = "presentation";

  private static final String FIELD_THEME = "theme";
  private static final String FIELD_BACKGROUND = "background";
  private static final String FIELD_PORTRAIT = "portrait";
  private static final String FIELD_SCENE = "scene";
  private static final String FIELD_MOOD = "mood";
  private static final String FIELD_SIZE = "size";
  private static final String FIELD_HEIGHT = "height";
  private static final String FIELD_CLOSE_BUTTON = "close_button";
  private static final String CUSTOM_THEME_SEPARATOR = ":";

  private DialogPresentationParser() {}

  static DialogPresentation parse(
      JsonObject ownerJson,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!ownerJson.has(FIELD_PRESENTATION)) {
      return DialogPresentation.EMPTY;
    }

    if (!ownerJson.get(FIELD_PRESENTATION).isJsonObject()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.DIALOG,
              id,
              filePath,
              path,
              Map.of("expected", "object")));
      return DialogPresentation.EMPTY;
    }

    JsonObject presentationJson = ownerJson.getAsJsonObject(FIELD_PRESENTATION);
    return new DialogPresentation(
        parseTheme(presentationJson, path, id, filePath, issues),
        parseTexture(presentationJson, FIELD_BACKGROUND, path, id, filePath, issues),
        parseTexture(presentationJson, FIELD_PORTRAIT, path, id, filePath, issues),
        parseTexture(presentationJson, FIELD_SCENE, path, id, filePath, issues),
        parseEnum(presentationJson, FIELD_MOOD, DialogMood.class, path, id, filePath, issues),
        parseEnum(presentationJson, FIELD_SIZE, DialogSizing.class, path, id, filePath, issues),
        OptionalFieldReader.positiveInteger(
            presentationJson,
            FIELD_HEIGHT,
            path + "." + FIELD_HEIGHT,
            ContentType.DIALOG,
            id,
            filePath,
            issues),
        parseCloseButton(presentationJson, path, id, filePath, issues));
  }

  private static Optional<Boolean> parseCloseButton(
      JsonObject presentationJson,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!presentationJson.has(FIELD_CLOSE_BUTTON)) {
      return Optional.empty();
    }

    return Optional.of(
        OptionalFieldReader.booleanValue(
            presentationJson,
            FIELD_CLOSE_BUTTON,
            path + "." + FIELD_CLOSE_BUTTON,
            true,
            ContentType.DIALOG,
            id,
            filePath,
            issues));
  }

  private static <E extends Enum<E>> Optional<E> parseEnum(
      JsonObject presentationJson,
      String field,
      Class<E> enumType,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    return OptionalFieldReader.enumValue(
        presentationJson,
        field,
        path + "." + field,
        enumType,
        ContentType.DIALOG,
        id,
        filePath,
        issues);
  }

  private static Optional<ResourceLocation> parseTexture(
      JsonObject presentationJson,
      String field,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    return OptionalFieldReader.resourceLocation(
        presentationJson, field, path + "." + field, ContentType.DIALOG, id, filePath, issues);
  }

  private static Optional<DialogThemeReference> parseTheme(
      JsonObject presentationJson,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    JsonElement themeJson = presentationJson.get(FIELD_THEME);
    boolean isCustomTheme =
        themeJson != null
            && themeJson.isJsonPrimitive()
            && themeJson.getAsString().contains(CUSTOM_THEME_SEPARATOR);
    if (isCustomTheme) {
      return parseTexture(presentationJson, FIELD_THEME, path, id, filePath, issues)
          .map(DialogThemeReference::custom);
    }

    return parseEnum(
            presentationJson, FIELD_THEME, DialogStyle.class, path, id, filePath, issues)
        .map(DialogThemeReference::standard);
  }
}
