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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepTrigger;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LocationStepTypeTest {

  private static final ResourceLocation QUEST_ID = new ResourceLocation("test", "quest");

  private static RawQuestStep step(String json) {
    return new RawQuestStep(
        "reach_ruins", LocationStepType.TYPE_ID, JsonParser.parseString(json).getAsJsonObject());
  }

  @Test
  void stepTypeIsSupported() {
    assertTrue(new LocationStepType().supported());
  }

  @Test
  void validateAcceptsCompleteDefinition() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(
            QUEST_ID,
            step(
                """
                {"dimension": "minecraft:overworld", "x": 120, "y": 64, "z": -340, "radius": 5}
                """),
            "file",
            issues);

    assertTrue(issues.isEmpty());
  }

  @Test
  void validateAcceptsMissingRadiusAsDefault() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(
            QUEST_ID,
            step("{\"dimension\": \"minecraft:overworld\", \"x\": 0, \"y\": 64, \"z\": 0}"),
            "file",
            issues);

    assertTrue(issues.isEmpty());
  }

  @Test
  void validateReportsMissingDimension() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(QUEST_ID, step("{\"x\": 0, \"y\": 64, \"z\": 0}"), "file", issues);

    assertEquals(1, issues.size());
    assertEquals(IssueCode.MISSING_FIELD, issues.get(0).code());
  }

  @Test
  void validateReportsInvalidDimension() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(
            QUEST_ID,
            step("{\"dimension\": \"Not A Dimension\", \"x\": 0, \"y\": 64, \"z\": 0}"),
            "file",
            issues);

    assertEquals(1, issues.size());
    assertEquals(IssueCode.INVALID_RESOURCE_LOCATION, issues.get(0).code());
  }

  @Test
  void validateReportsMissingCoordinates() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(QUEST_ID, step("{\"dimension\": \"minecraft:overworld\"}"), "file", issues);

    assertEquals(3, issues.size());
    assertTrue(issues.stream().allMatch(issue -> issue.code() == IssueCode.MISSING_FIELD));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 5, 16, 40, 63, 64, 100})
  void everyPositionInsideTheRadiusIsTriggered(int radius) {
    ResourceLocation dimension = new ResourceLocation("overworld");
    BlockPos center = new BlockPos(-7, 64, 25);
    Set<QuestStepTrigger> triggers =
        new LocationStepType()
            .triggers(
                step(
                    "{\"dimension\": \"minecraft:overworld\", \"x\": -7, \"y\": 64, \"z\": 25,"
                        + " \"radius\": "
                        + radius
                        + "}"));

    for (int offsetX = -radius; offsetX <= radius; offsetX++) {
      for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
        BlockPos position = center.offset(offsetX, 0, offsetZ);
        if (position.distSqr(center) <= (double) radius * radius) {
          assertTrue(
              triggers.contains(QuestStepTrigger.blockChange(dimension))
                  || triggers.contains(
                      QuestStepTrigger.blockChange(dimension, new ChunkPos(position))),
              () -> "No trigger at " + position);
        }
      }
    }
  }

  @Test
  void validateReportsNonPositiveRadius() {
    List<ContentIssue> issues = new ArrayList<>();
    new LocationStepType()
        .validate(
            QUEST_ID,
            step(
                "{\"dimension\": \"minecraft:overworld\","
                    + " \"x\": 0, \"y\": 64, \"z\": 0, \"radius\": 0}"),
            "file",
            issues);

    assertEquals(1, issues.size());
    assertEquals(IssueCode.INVALID_FIELD_TYPE, issues.get(0).code());
  }
}
