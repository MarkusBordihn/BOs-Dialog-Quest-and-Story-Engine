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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class QuestMarkerDeriverTest {

  private static final ResourceLocation QUEST_ID = new ResourceLocation("test", "villager_quest");
  private static final ResourceLocation EXCLAMATION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_EXCLAMATION);
  private static final ResourceLocation QUESTION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_QUESTION);

  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @AfterEach
  void restoreRegistry() {
    if (this.registrySnapshot != null) {
      QuestRegistryTestSupport.restore(this.registrySnapshot);
    }
  }

  private void installQuest(RawQuestStep... steps) {
    Map<String, RawQuestStep> stepMap = new LinkedHashMap<>();
    for (RawQuestStep step : steps) {
      stepMap.put(step.id(), step);
    }
    this.registrySnapshot =
        QuestRegistryTestSupport.install(
            Map.of(
                QUEST_ID,
                new QuestDefinition(
                    QUEST_ID,
                    1,
                    NarrativeMetadata.EMPTY,
                    new DisplaySection(
                        "title", "desc", Optional.empty(), Optional.empty(), Optional.empty(), 0),
                    new LogicSection(
                        Optional.of((Condition) conditionContext -> true),
                        QuestPrerequisites.NONE,
                        stepMap,
                        CompletionPolicy.ALL_STEPS,
                        true),
                    ActionList.EMPTY,
                    RewardSection.EMPTY)));
  }

  private static RawQuestStep step(String id, String type, String extraFields) {
    String suffix = extraFields.isEmpty() ? "" : ", " + extraFields;
    return new RawQuestStep(
        id,
        new ResourceLocation(type),
        JsonParser.parseString("{\"type\":\"" + type + "\"" + suffix + "}").getAsJsonObject());
  }

  @Test
  void availableQuestWithInteractStepGetsExclamationMarker() {
    installQuest(step("talk", "dqse:interact_entity", "\"target\": \"minecraft:villager\""));
    PlayerState playerState = new PlayerState(UUID.randomUUID());

    List<ClientMarker> markers = QuestMarkerDeriver.derive(null, playerState);

    assertEquals(1, markers.size());
    assertEquals(EXCLAMATION_ITEM_ID, markers.get(0).itemId());
    MarkerTarget.EntityTypeTarget target =
        (MarkerTarget.EntityTypeTarget) markers.get(0).target();
    assertEquals(new ResourceLocation("minecraft", "villager"), target.entityTypeId());
  }

  @Test
  void activeQuestWithActiveInteractStepGetsQuestionMarker() {
    installQuest(
        step("collect", "dqse:collect_item", "\"item\": \"minecraft:white_wool\", \"count\": 8"),
        step("deliver", "dqse:interact_entity", "\"target\": \"minecraft:villager\""));
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    QuestProgress questProgress = playerState.getOrCreateQuest(QUEST_ID, QuestState.ACTIVE);
    questProgress.putStep("collect", new StepProgress(StepState.ACTIVE, 4, 8));
    questProgress.putStep("deliver", new StepProgress(StepState.ACTIVE, 0, 1));

    List<ClientMarker> markers = QuestMarkerDeriver.derive(null, playerState);

    assertEquals(1, markers.size());
    assertEquals(QUESTION_ITEM_ID, markers.get(0).itemId());
    assertTrue(markers.get(0).statusText().isPresent());
    assertEquals(QUEST_ID, markers.get(0).statusText().get().questId().orElse(null));
    assertEquals("collect", markers.get(0).statusText().get().stepId().orElse(null));
  }

  @Test
  void completedInteractStepGetsNoMarker() {
    installQuest(step("deliver", "dqse:interact_entity", "\"target\": \"minecraft:villager\""));
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    QuestProgress questProgress = playerState.getOrCreateQuest(QUEST_ID, QuestState.ACTIVE);
    questProgress.putStep("deliver", new StepProgress(StepState.COMPLETED, 1, 1));

    List<ClientMarker> markers = QuestMarkerDeriver.derive(null, playerState);

    assertTrue(markers.isEmpty());
  }

  @Test
  void entityUuidTargetIsDerivedAsEntityTarget() {
    UUID entityUuid = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    installQuest(step("talk", "dqse:interact_entity", "\"target\": \"" + entityUuid + "\""));
    PlayerState playerState = new PlayerState(UUID.randomUUID());

    List<ClientMarker> markers = QuestMarkerDeriver.derive(null, playerState);

    assertEquals(1, markers.size());
    MarkerTarget.EntityTarget target = (MarkerTarget.EntityTarget) markers.get(0).target();
    assertEquals(entityUuid, target.entityId());
  }

  @Test
  void questWithoutInteractStepsGetsNoMarkers() {
    installQuest(step("hunt", "dqse:kill_entity", "\"entity\": \"minecraft:zombie\""));
    PlayerState playerState = new PlayerState(UUID.randomUUID());

    List<ClientMarker> markers = QuestMarkerDeriver.derive(null, playerState);

    assertTrue(markers.isEmpty());
  }
}
