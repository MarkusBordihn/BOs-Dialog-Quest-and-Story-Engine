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

package de.markusbordihn.dialogqueststoryengine.content.interaction;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBindingKind;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.RegistryReferenceValidator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

final class InteractionBindingParser {

  private static final String FIELD_BINDING = "binding";
  private static final String FIELD_BINDING_KIND = "kind";
  private static final String FIELD_TARGET_ID = "target_id";
  private static final String FIELD_DIMENSION = "dimension";
  private static final String FIELD_POS_X = "x";
  private static final String FIELD_POS_Y = "y";
  private static final String FIELD_POS_Z = "z";
  private static final String FIELD_AREA_MIN = "min";
  private static final String FIELD_AREA_MAX = "max";
  private static final String FIELD_AREA_CENTER = "center";
  private static final String FIELD_AREA_RADIUS = "radius";
  private static final String FIELD_ITEM = "item";

  private InteractionBindingParser() {}

  static InteractionBinding parseBinding(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!jsonObject.has(FIELD_BINDING)) {
      return InteractionBinding.UnboundBinding.INSTANCE;
    }

    Optional<JsonObject> binding =
        OptionalFieldReader.object(
            jsonObject,
            FIELD_BINDING,
            FIELD_BINDING,
            ContentType.INTERACTION,
            id,
            filePath,
            issues);
    if (binding.isEmpty()) {
      return null;
    }

    JsonObject bindingJson = binding.get();

    if (!bindingJson.has(FIELD_BINDING_KIND)
        || !bindingJson.get(FIELD_BINDING_KIND).isJsonPrimitive()) {
      issues.add(
          ContentIssue.of(
              IssueCode.MISSING_FIELD,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + FIELD_BINDING_KIND));
      return null;
    }

    String kindKey = bindingJson.get(FIELD_BINDING_KIND).getAsString();
    Optional<InteractionBindingKind> kind = InteractionBindingKind.fromKey(kindKey);
    if (kind.isEmpty()) {
      issues.add(
          ContentIssue.of(
              IssueCode.UNKNOWN_BINDING_KIND,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + FIELD_BINDING_KIND,
              Map.of("value", kindKey)));
      return null;
    }

    if (kind.get() == InteractionBindingKind.ENTITY) {
      return parseEntityBinding(bindingJson, id, filePath, issues);
    }

    if (kind.get() == InteractionBindingKind.BLOCK) {
      return parseBlockBinding(bindingJson, id, filePath, issues);
    }

    if (kind.get() == InteractionBindingKind.PLAYER) {
      return new InteractionBinding.PlayerBinding();
    }

    if (kind.get() == InteractionBindingKind.AREA) {
      return parseAreaBinding(bindingJson, id, filePath, issues);
    }

    if (kind.get() == InteractionBindingKind.ITEM) {
      return parseItemBinding(bindingJson, id, filePath, issues);
    }

    if (kind.get() == InteractionBindingKind.UNBOUND) {
      return InteractionBinding.UnboundBinding.INSTANCE;
    }

    issues.add(
        ContentIssue.of(
            IssueCode.UNKNOWN_BINDING_KIND,
            ContentType.INTERACTION,
            id,
            filePath,
            FIELD_BINDING + "." + FIELD_BINDING_KIND,
            Map.of("value", kindKey, "note", "not yet supported in V1")));

    return null;
  }

  private static InteractionBinding.EntityBinding parseEntityBinding(
      JsonObject bindingJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Optional<String> targetIdString =
        JsonFieldReader.readString(
            bindingJson, FIELD_TARGET_ID, ContentType.INTERACTION, id, filePath, issues);
    ResourceLocation dimension = parseDimension(bindingJson, id, filePath, issues);

    if (targetIdString.isEmpty() || dimension == null) {
      return null;
    }

    UUID targetId;
    try {
      targetId = UUID.fromString(targetIdString.get());
    } catch (IllegalArgumentException e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_UUID,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + FIELD_TARGET_ID,
              Map.of("value", targetIdString.get())));
      return null;
    }

    return new InteractionBinding.EntityBinding(targetId, dimension);
  }

  private static InteractionBinding.BlockBinding parseBlockBinding(
      JsonObject bindingJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    ResourceLocation dimension = parseDimension(bindingJson, id, filePath, issues);
    if (dimension == null) {
      return null;
    }

    if (!bindingJson.has(FIELD_POS_X)
        || !bindingJson.has(FIELD_POS_Y)
        || !bindingJson.has(FIELD_POS_Z)) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_BLOCK_POS,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING,
              Map.of("missing", "x/y/z")));
      return null;
    }

    try {
      int x = bindingJson.get(FIELD_POS_X).getAsInt();
      int y = bindingJson.get(FIELD_POS_Y).getAsInt();
      int z = bindingJson.get(FIELD_POS_Z).getAsInt();
      return new InteractionBinding.BlockBinding(new BlockPos(x, y, z), dimension);
    } catch (Exception e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_BLOCK_POS,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING,
              Map.of("reason", "non-integer values")));
      return null;
    }
  }

  static boolean bindingMatchesEvent(
      InteractionEventType event, InteractionBinding binding) {
    InteractionBindingKind kind = binding.kind();
    return switch (event) {
      case ON_PLAYER_JOIN -> kind == InteractionBindingKind.PLAYER;
      case ON_AREA_ENTER -> kind == InteractionBindingKind.AREA;
      case ON_ITEM_USE -> kind == InteractionBindingKind.ITEM;
      default ->
          kind != InteractionBindingKind.PLAYER
              && kind != InteractionBindingKind.AREA
              && kind != InteractionBindingKind.ITEM;
    };
  }

  private static InteractionBinding.AreaBinding parseAreaBinding(
      JsonObject bindingJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    ResourceLocation dimension = parseDimension(bindingJson, id, filePath, issues);
    if (dimension == null) {
      return null;
    }

    if (bindingJson.has(FIELD_AREA_MIN) && bindingJson.has(FIELD_AREA_MAX)) {
      BlockPos minCorner = parseBlockPosObject(bindingJson, FIELD_AREA_MIN, id, filePath, issues);
      BlockPos maxCorner = parseBlockPosObject(bindingJson, FIELD_AREA_MAX, id, filePath, issues);
      if (minCorner == null || maxCorner == null) {
        return null;
      }

      return new InteractionBinding.AreaBinding(dimension, minCorner, maxCorner);
    }

    if (bindingJson.has(FIELD_AREA_CENTER) && bindingJson.has(FIELD_AREA_RADIUS)) {
      BlockPos center = parseBlockPosObject(bindingJson, FIELD_AREA_CENTER, id, filePath, issues);
      if (center == null) {
        return null;
      }

      int radius;
      try {
        radius = bindingJson.get(FIELD_AREA_RADIUS).getAsInt();
      } catch (Exception e) {
        radius = 0;
      }
      if (radius <= 0) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.INTERACTION,
                id,
                filePath,
                FIELD_BINDING + "." + FIELD_AREA_RADIUS,
                Map.of("expected", "positive integer")));
        return null;
      }

      return new InteractionBinding.AreaBinding(
          dimension,
          center.offset(-radius, -radius, -radius),
          center.offset(radius, radius, radius));
    }

    issues.add(
        ContentIssue.of(
            IssueCode.MISSING_FIELD,
            ContentType.INTERACTION,
            id,
            filePath,
            FIELD_BINDING + "." + FIELD_AREA_MIN + "/" + FIELD_AREA_MAX));
    return null;
  }

  private static InteractionBinding.ItemBinding parseItemBinding(
      JsonObject bindingJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Optional<String> itemString =
        JsonFieldReader.readString(
            bindingJson, FIELD_ITEM, ContentType.INTERACTION, id, filePath, issues);
    if (itemString.isEmpty()) {
      return null;
    }

    ResourceLocation itemId = ResourceLocation.tryParse(itemString.get());
    if (itemId == null) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_RESOURCE_LOCATION,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + FIELD_ITEM,
              Map.of("value", itemString.get())));
      return null;
    }

    if (!RegistryReferenceValidator.requireRegistered(
        BuiltInRegistries.ITEM,
        itemId,
        ContentType.INTERACTION,
        id,
        filePath,
        FIELD_BINDING + "." + FIELD_ITEM,
        issues)) {
      return null;
    }

    return new InteractionBinding.ItemBinding(itemId);
  }

  private static ResourceLocation parseDimension(
      JsonObject bindingJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Optional<String> dimensionString =
        JsonFieldReader.readString(
            bindingJson, FIELD_DIMENSION, ContentType.INTERACTION, id, filePath, issues);
    if (dimensionString.isEmpty()) {
      return null;
    }

    try {
      return new ResourceLocation(dimensionString.get());
    } catch (ResourceLocationException e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_RESOURCE_LOCATION,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + FIELD_DIMENSION,
              Map.of("value", dimensionString.get())));
      return null;
    }
  }

  private static BlockPos parseBlockPosObject(
      JsonObject bindingJson,
      String field,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!bindingJson.has(field) || !bindingJson.get(field).isJsonObject()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_BLOCK_POS,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + field,
              Map.of("expected", "object with x/y/z")));
      return null;
    }

    JsonObject positionJson = bindingJson.getAsJsonObject(field);
    if (!positionJson.has(FIELD_POS_X)
        || !positionJson.has(FIELD_POS_Y)
        || !positionJson.has(FIELD_POS_Z)) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_BLOCK_POS,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + field,
              Map.of("missing", "x/y/z")));
      return null;
    }

    try {
      return new BlockPos(
          positionJson.get(FIELD_POS_X).getAsInt(),
          positionJson.get(FIELD_POS_Y).getAsInt(),
          positionJson.get(FIELD_POS_Z).getAsInt());
    } catch (Exception e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_BLOCK_POS,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING + "." + field,
              Map.of("reason", "non-integer values")));
      return null;
    }
  }
}
