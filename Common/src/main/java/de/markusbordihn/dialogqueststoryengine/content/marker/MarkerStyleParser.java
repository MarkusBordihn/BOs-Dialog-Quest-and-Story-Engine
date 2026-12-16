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

package de.markusbordihn.dialogqueststoryengine.content.marker;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class MarkerStyleParser {

  private static final String FIELD_POS_X = "x";
  private static final String FIELD_POS_Y = "y";
  private static final String FIELD_POS_Z = "z";
  private static final String FIELD_APPEARANCE = "appearance";
  private static final String FIELD_OFFSET = "offset";
  private static final String FIELD_SCALE = "scale";
  private static final String FIELD_ALPHA = "alpha";
  private static final String FIELD_TINT = "tint";
  private static final String FIELD_BILLBOARD = "billboard";
  private static final String FIELD_SPIN = "spin";
  private static final String FIELD_BOB = "bob";
  private static final String FIELD_STATUS = "status";
  private static final String FIELD_STATUS_TEXT = "text";
  private static final String FIELD_STATUS_TEXT_KEY = "text_key";
  private static final String FIELD_STATUS_QUEST = "quest";
  private static final String FIELD_STATUS_STEP = "step";
  private static final String FIELD_STATUS_COLOR = "color";

  private MarkerStyleParser() {}

  static MarkerAppearance parseAppearance(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!jsonObject.has(FIELD_APPEARANCE)) {
      return MarkerAppearance.DEFAULT;
    }

    if (!jsonObject.get(FIELD_APPEARANCE).isJsonObject()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.MARKER,
              id,
              filePath,
              FIELD_APPEARANCE,
              Map.of("expected", "object")));
      return null;
    }

    JsonObject appearanceJson = jsonObject.getAsJsonObject(FIELD_APPEARANCE);
    float offsetX = MarkerAppearance.DEFAULT.offsetX();
    float offsetY = MarkerAppearance.DEFAULT.offsetY();
    float offsetZ = MarkerAppearance.DEFAULT.offsetZ();
    if (appearanceJson.has(FIELD_OFFSET) && appearanceJson.get(FIELD_OFFSET).isJsonObject()) {
      JsonObject offsetJson = appearanceJson.getAsJsonObject(FIELD_OFFSET);
      offsetX = readFloat(offsetJson, FIELD_POS_X, offsetX);
      offsetY = readFloat(offsetJson, FIELD_POS_Y, offsetY);
      offsetZ = readFloat(offsetJson, FIELD_POS_Z, offsetZ);
    }

    float scale = readFloat(appearanceJson, FIELD_SCALE, MarkerAppearance.DEFAULT.scale());
    float alpha = readFloat(appearanceJson, FIELD_ALPHA, MarkerAppearance.CLIENT_DEFAULT_ALPHA);
    if (appearanceJson.has(FIELD_ALPHA) && (alpha < 0.0f || alpha > 1.0f)) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.MARKER,
              id,
              filePath,
              FIELD_APPEARANCE + "." + FIELD_ALPHA,
              Map.of("expected", "number between 0 and 1")));
      return null;
    }

    int tintColor = MarkerAppearance.CLIENT_DEFAULT_TINT;
    if (appearanceJson.has(FIELD_TINT)) {
      Integer parsedTint =
          parseColor(
              appearanceJson,
              FIELD_TINT,
              FIELD_APPEARANCE + "." + FIELD_TINT,
              id,
              filePath,
              issues);
      if (parsedTint == null) {
        return null;
      }
      tintColor = parsedTint;
    }

    boolean billboard =
        readBoolean(appearanceJson, FIELD_BILLBOARD, MarkerAppearance.DEFAULT.billboard());
    boolean spin = readBoolean(appearanceJson, FIELD_SPIN, MarkerAppearance.DEFAULT.spin());
    boolean bob = readBoolean(appearanceJson, FIELD_BOB, MarkerAppearance.DEFAULT.bob());

    return new MarkerAppearance(
        offsetX, offsetY, offsetZ, scale, alpha, tintColor, billboard, spin, bob);
  }

  static MarkerStatusText parseStatusText(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!jsonObject.get(FIELD_STATUS).isJsonObject()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.MARKER,
              id,
              filePath,
              FIELD_STATUS,
              Map.of("expected", "object")));
      return null;
    }

    JsonObject statusJson = jsonObject.getAsJsonObject(FIELD_STATUS);
    boolean hasLiteral =
        statusJson.has(FIELD_STATUS_TEXT) && statusJson.get(FIELD_STATUS_TEXT).isJsonPrimitive();
    boolean hasKey =
        statusJson.has(FIELD_STATUS_TEXT_KEY)
            && statusJson.get(FIELD_STATUS_TEXT_KEY).isJsonPrimitive();
    if (hasLiteral == hasKey) {
      issues.add(
          ContentIssue.of(
              hasLiteral ? IssueCode.LOCALIZED_TEXT_CONFLICT : IssueCode.MISSING_FIELD,
              ContentType.MARKER,
              id,
              filePath,
              FIELD_STATUS + "." + FIELD_STATUS_TEXT));
      return null;
    }

    String value =
        hasLiteral
            ? statusJson.get(FIELD_STATUS_TEXT).getAsString()
            : statusJson.get(FIELD_STATUS_TEXT_KEY).getAsString();

    Optional<ResourceLocation> questId = Optional.empty();
    if (statusJson.has(FIELD_STATUS_QUEST)
        && statusJson.get(FIELD_STATUS_QUEST).isJsonPrimitive()) {
      ResourceLocation parsedQuestId =
          ResourceLocation.tryParse(statusJson.get(FIELD_STATUS_QUEST).getAsString());
      if (parsedQuestId == null) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_RESOURCE_LOCATION,
                ContentType.MARKER,
                id,
                filePath,
                FIELD_STATUS + "." + FIELD_STATUS_QUEST,
                Map.of("value", statusJson.get(FIELD_STATUS_QUEST).getAsString())));
        return null;
      }
      questId = Optional.of(parsedQuestId);
    }

    Optional<String> stepId =
        statusJson.has(FIELD_STATUS_STEP) && statusJson.get(FIELD_STATUS_STEP).isJsonPrimitive()
            ? Optional.of(statusJson.get(FIELD_STATUS_STEP).getAsString())
            : Optional.empty();

    int color = MarkerStatusText.CLIENT_DEFAULT_COLOR;
    if (statusJson.has(FIELD_STATUS_COLOR)) {
      Integer parsedColor =
          parseColor(
              statusJson,
              FIELD_STATUS_COLOR,
              FIELD_STATUS + "." + FIELD_STATUS_COLOR,
              id,
              filePath,
              issues);
      if (parsedColor == null) {
        return null;
      }
      color = parsedColor;
    }

    return new MarkerStatusText(hasLiteral, value, questId, stepId, color);
  }

  private static Integer parseColor(
      JsonObject jsonObject,
      String field,
      String fieldPath,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    String colorValue =
        jsonObject.get(field).isJsonPrimitive() ? jsonObject.get(field).getAsString() : "";
    if (colorValue.matches("#[0-9a-fA-F]{6}")) {
      return 0xFF000000 | Integer.parseInt(colorValue.substring(1), 16);
    }
    if (colorValue.matches("#[0-9a-fA-F]{8}")) {
      return (int) Long.parseLong(colorValue.substring(1), 16);
    }

    issues.add(
        ContentIssue.of(
            IssueCode.INVALID_COLOR,
            ContentType.MARKER,
            id,
            filePath,
            fieldPath,
            Map.of("value", colorValue)));
    return null;
  }

  private static float readFloat(JsonObject jsonObject, String field, float defaultValue) {
    if (!jsonObject.has(field) || !jsonObject.get(field).isJsonPrimitive()) {
      return defaultValue;
    }

    try {
      return jsonObject.get(field).getAsFloat();
    } catch (Exception e) {
      return defaultValue;
    }
  }

  private static boolean readBoolean(JsonObject jsonObject, String field, boolean defaultValue) {
    if (!jsonObject.has(field)
        || !jsonObject.get(field).isJsonPrimitive()
        || !jsonObject.get(field).getAsJsonPrimitive().isBoolean()) {
      return defaultValue;
    }

    return jsonObject.get(field).getAsBoolean();
  }
}
