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

package de.markusbordihn.dialogqueststoryengine.quest.step.types;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepContext;
import de.markusbordihn.dialogqueststoryengine.registry.QuestStepHandler;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

public final class LocationStepType implements QuestStepHandler {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "location");

  static final String FIELD_DIMENSION = "dimension";
  static final String FIELD_X = "x";
  static final String FIELD_Y = "y";
  static final String FIELD_Z = "z";
  static final String FIELD_RADIUS = "radius";

  static final int DEFAULT_RADIUS = 3;

  @Override
  public void validate(
      ResourceLocation questId, RawQuestStep step, String filePath, List<ContentIssue> issues) {
    JsonObject jsonObject = step.typeSpecificJson();
    String fieldPathPrefix = "logic.steps." + step.id() + ".";

    if (!jsonObject.has(FIELD_DIMENSION) || !jsonObject.get(FIELD_DIMENSION).isJsonPrimitive()) {
      issues.add(
          ContentIssue.of(
              IssueCode.MISSING_FIELD,
              ContentType.QUEST,
              questId,
              filePath,
              fieldPathPrefix + FIELD_DIMENSION));
    } else {
      String dimensionValue = jsonObject.get(FIELD_DIMENSION).getAsString();
      if (ResourceLocation.tryParse(dimensionValue) == null) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_RESOURCE_LOCATION,
                ContentType.QUEST,
                questId,
                filePath,
                fieldPathPrefix + FIELD_DIMENSION,
                Map.of("value", dimensionValue)));
      }
    }

    for (String coordinateField : List.of(FIELD_X, FIELD_Y, FIELD_Z)) {
      if (!jsonObject.has(coordinateField)
          || !jsonObject.get(coordinateField).isJsonPrimitive()
          || !jsonObject.get(coordinateField).getAsJsonPrimitive().isNumber()) {
        issues.add(
            ContentIssue.of(
                IssueCode.MISSING_FIELD,
                ContentType.QUEST,
                questId,
                filePath,
                fieldPathPrefix + coordinateField));
      }
    }

    if (jsonObject.has(FIELD_RADIUS)) {
      int radius = readRadius(jsonObject);
      if (radius <= 0) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.QUEST,
                questId,
                filePath,
                fieldPathPrefix + FIELD_RADIUS,
                Map.of("expected", "positive integer")));
      }
    }
  }

  @Override
  public void onPlayerBlockChange(QuestStepContext context) {
    Player player = context.player();
    if (player == null) {
      return;
    }

    JsonObject jsonObject = context.step().typeSpecificJson();
    if (!jsonObject.has(FIELD_DIMENSION)
        || !jsonObject.has(FIELD_X)
        || !jsonObject.has(FIELD_Y)
        || !jsonObject.has(FIELD_Z)) {
      return;
    }

    ResourceLocation dimension =
        ResourceLocation.tryParse(jsonObject.get(FIELD_DIMENSION).getAsString());
    if (dimension == null || !player.level().dimension().location().equals(dimension)) {
      return;
    }

    BlockPos targetPosition =
        new BlockPos(
            jsonObject.get(FIELD_X).getAsInt(),
            jsonObject.get(FIELD_Y).getAsInt(),
            jsonObject.get(FIELD_Z).getAsInt());
    int radius = readRadius(jsonObject);
    if (radius <= 0) {
      return;
    }

    if (player.blockPosition().distSqr(targetPosition) <= (double) radius * radius) {
      context.setProgress(1);
    }
  }

  private static int readRadius(JsonObject jsonObject) {
    if (!jsonObject.has(FIELD_RADIUS) || !jsonObject.get(FIELD_RADIUS).isJsonPrimitive()) {
      return DEFAULT_RADIUS;
    }

    try {
      return jsonObject.get(FIELD_RADIUS).getAsInt();
    } catch (Exception e) {
      return 0;
    }
  }
}
