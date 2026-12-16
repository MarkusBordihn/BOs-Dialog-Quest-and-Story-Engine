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
import de.markusbordihn.dialogqueststoryengine.data.json.RegistryReferenceValidator;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

final class MarkerTargetParser {

  private static final String FIELD_TARGET = "target";
  private static final String FIELD_TARGET_KIND = "kind";
  private static final String FIELD_ENTITY_ID = "entity_id";
  private static final String FIELD_ENTITY_TYPE = "entity_type";
  private static final String FIELD_DIMENSION = "dimension";
  private static final String FIELD_POS_X = "x";
  private static final String FIELD_POS_Y = "y";
  private static final String FIELD_POS_Z = "z";
  private static final String TARGET_KIND_ENTITY = "entity";
  private static final String TARGET_KIND_ENTITY_TYPE = "entity_type";
  private static final String TARGET_KIND_BLOCK = "block";

  private MarkerTargetParser() {}

  static MarkerTarget parseTarget(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!jsonObject.has(FIELD_TARGET) || !jsonObject.get(FIELD_TARGET).isJsonObject()) {
      issues.add(
          ContentIssue.of(IssueCode.MISSING_FIELD, ContentType.MARKER, id, filePath, FIELD_TARGET));
      return null;
    }

    JsonObject targetJson = jsonObject.getAsJsonObject(FIELD_TARGET);
    Optional<String> kind =
        JsonFieldReader.readString(
            targetJson, FIELD_TARGET_KIND, ContentType.MARKER, id, filePath, issues);
    if (kind.isEmpty()) {
      return null;
    }

    return switch (kind.get()) {
      case TARGET_KIND_ENTITY -> parseEntityTarget(targetJson, id, filePath, issues);
      case TARGET_KIND_ENTITY_TYPE -> parseEntityTypeTarget(targetJson, id, filePath, issues);
      case TARGET_KIND_BLOCK -> parseBlockTarget(targetJson, id, filePath, issues);
      default -> {
        addIssue(
            IssueCode.INVALID_FIELD_TYPE,
            FIELD_TARGET + "." + FIELD_TARGET_KIND,
            Map.of("value", kind.get(), "expected", "entity, entity_type, or block"),
            id,
            filePath,
            issues);
        yield null;
      }
    };
  }

  private static MarkerTarget parseEntityTarget(
      JsonObject targetJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Optional<String> entityId =
        JsonFieldReader.readString(
            targetJson, FIELD_ENTITY_ID, ContentType.MARKER, id, filePath, issues);
    if (entityId.isEmpty()) {
      return null;
    }

    try {
      return new MarkerTarget.EntityTarget(UUID.fromString(entityId.get()));
    } catch (IllegalArgumentException e) {
      addIssue(
          IssueCode.INVALID_UUID,
          FIELD_TARGET + "." + FIELD_ENTITY_ID,
          Map.of("value", entityId.get()),
          id,
          filePath,
          issues);
      return null;
    }
  }

  private static MarkerTarget parseEntityTypeTarget(
      JsonObject targetJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    ResourceLocation entityType =
        parseResourceLocation(targetJson, FIELD_ENTITY_TYPE, id, filePath, issues);
    if (entityType == null
        || !RegistryReferenceValidator.requireRegistered(
            BuiltInRegistries.ENTITY_TYPE,
            entityType,
            ContentType.MARKER,
            id,
            filePath,
            FIELD_TARGET + "." + FIELD_ENTITY_TYPE,
            issues)) {
      return null;
    }

    return new MarkerTarget.EntityTypeTarget(entityType);
  }

  private static MarkerTarget parseBlockTarget(
      JsonObject targetJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    ResourceLocation dimension =
        parseResourceLocation(targetJson, FIELD_DIMENSION, id, filePath, issues);
    if (dimension == null) {
      return null;
    }

    if (!targetJson.has(FIELD_POS_X)
        || !targetJson.has(FIELD_POS_Y)
        || !targetJson.has(FIELD_POS_Z)) {
      addIssue(
          IssueCode.INVALID_BLOCK_POS,
          FIELD_TARGET,
          Map.of("missing", "x/y/z"),
          id,
          filePath,
          issues);
      return null;
    }

    try {
      return new MarkerTarget.BlockTarget(
          dimension,
          new BlockPos(
              targetJson.get(FIELD_POS_X).getAsInt(),
              targetJson.get(FIELD_POS_Y).getAsInt(),
              targetJson.get(FIELD_POS_Z).getAsInt()));
    } catch (RuntimeException e) {
      addIssue(
          IssueCode.INVALID_BLOCK_POS,
          FIELD_TARGET,
          Map.of("reason", "non-integer values"),
          id,
          filePath,
          issues);
      return null;
    }
  }

  private static ResourceLocation parseResourceLocation(
      JsonObject targetJson,
      String field,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<String> value =
        JsonFieldReader.readString(targetJson, field, ContentType.MARKER, id, filePath, issues);
    if (value.isEmpty()) {
      return null;
    }

    ResourceLocation resourceLocation = ResourceLocation.tryParse(value.get());
    if (resourceLocation == null) {
      addIssue(
          IssueCode.INVALID_RESOURCE_LOCATION,
          FIELD_TARGET + "." + field,
          Map.of("value", value.get()),
          id,
          filePath,
          issues);
    }
    return resourceLocation;
  }

  private static void addIssue(
      IssueCode code,
      String fieldPath,
      Map<String, String> details,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    issues.add(ContentIssue.of(code, ContentType.MARKER, id, filePath, fieldPath, details));
  }
}
