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
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.json.RegistryReferenceValidator;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public final class MarkerContentParser {

  static final String FIELD_ITEM = "item";
  static final String FIELD_STATUS = "status";
  static final String FIELD_CONDITIONS = "conditions";

  private MarkerContentParser() {}

  public static ParseResult<MarkerDefinition> parse(
      ResourceLocation id, String filePath, JsonObject jsonObject) {
    List<ContentIssue> issues = new ArrayList<>();

    Optional<Integer> schema =
        JsonFieldReader.readSchema(
            jsonObject,
            ContentType.MARKER,
            ContentType.MARKER.currentSchema(),
            id,
            filePath,
            issues);
    if (schema.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<String> itemString =
        JsonFieldReader.readString(
            jsonObject, FIELD_ITEM, ContentType.MARKER, id, filePath, issues);
    if (itemString.isEmpty()) {
      return ParseResult.failure(issues);
    }

    ResourceLocation itemId = ResourceLocation.tryParse(itemString.get());
    if (itemId == null
        || !RegistryReferenceValidator.requireRegistered(
            BuiltInRegistries.ITEM, itemId, ContentType.MARKER, id, filePath, FIELD_ITEM, issues)) {
      if (itemId == null) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_RESOURCE_LOCATION,
                ContentType.MARKER,
                id,
                filePath,
                FIELD_ITEM,
                Map.of("value", itemString.get())));
      }
      return ParseResult.failure(issues);
    }

    MarkerTarget target = MarkerTargetParser.parseTarget(jsonObject, id, filePath, issues);
    if (target == null) {
      return ParseResult.failure(issues);
    }

    MarkerAppearance appearance =
        MarkerStyleParser.parseAppearance(jsonObject, id, filePath, issues);
    if (appearance == null) {
      return ParseResult.failure(issues);
    }

    Optional<MarkerStatusText> statusText = Optional.empty();
    if (jsonObject.has(FIELD_STATUS)) {
      MarkerStatusText parsedStatusText =
          MarkerStyleParser.parseStatusText(jsonObject, id, filePath, issues);
      if (parsedStatusText == null) {
        return ParseResult.failure(issues);
      }
      statusText = Optional.of(parsedStatusText);
    }

    ConditionGroup conditions =
        ConditionParser.parseConditionsField(
            jsonObject, FIELD_CONDITIONS, ContentType.MARKER, id, filePath, issues);

    return ParseResult.success(
        new MarkerDefinition(
            id,
            schema.get(),
            itemId,
            target,
            appearance,
            statusText,
            conditions,
            MarkerSource.DATAPACK),
        issues);
  }

}
