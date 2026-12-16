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
import de.markusbordihn.dialogqueststoryengine.api.quest.QuestManager;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestTestFixtures;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Quest lifecycle driven only by a UUID - no ServerPlayer, e.g. an NPC quest owner")
class HeadlessQuestWorkflowTest {

  private static final ResourceLocation QUEST_ID = new ResourceLocation("test", "npc_level_up");
  private static final UUID NPC_UUID = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    Map<String, RawQuestStep> steps = new LinkedHashMap<>();
    steps.put(
        "gather",
        new RawQuestStep(
            "gather",
            new ResourceLocation("dqse", "manual"),
            Optional.empty(),
            List.of(),
            JsonParser.parseString("{\"type\":\"dqse:manual\",\"required\":3}").getAsJsonObject()));
    steps.put(
        "turn_in",
        new RawQuestStep(
            "turn_in",
            new ResourceLocation("dqse", "manual"),
            Optional.empty(),
            List.of("gather"),
            JsonParser.parseString("{\"type\":\"dqse:manual\"}").getAsJsonObject()));

    QuestTestFixtures.installDefinitions(
        Map.of(
            QUEST_ID,
            new QuestDefinition(
                QUEST_ID,
                1,
                NarrativeMetadata.EMPTY,
                new DisplaySection(
                    "title",
                    "description",
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    0),
                new LogicSection(
                    Optional.empty(),
                    QuestPrerequisites.NONE,
                    steps,
                    CompletionPolicy.ALL_STEPS,
                    true),
                ActionList.EMPTY,
                RewardSection.EMPTY)));
    PlayerStateService.onPlayerDataLoaded(NPC_UUID, new CompoundTag());
  }

  @AfterEach
  void tearDown() {
    PlayerStateService.markPlayerDataSaved(NPC_UUID);
    PlayerStateService.onPlayerLoggedOut(NPC_UUID);
    PlayerStateEvents.clearAll();
    QuestTestFixtures.clear();
  }

  @Test
  void questCompletesThroughUuidApiOnly() {
    QuestManager.start(NPC_UUID, QUEST_ID);
    QuestProgress questProgress = QuestManager.questProgress(NPC_UUID, QUEST_ID).orElseThrow();
    assertEquals(QuestState.ACTIVE, questProgress.state());
    assertEquals(StepState.ACTIVE, questProgress.steps().get("gather").state());

    QuestManager.progressStep(NPC_UUID, QUEST_ID, "gather", 1);
    assertEquals(QuestState.ACTIVE, questProgress.state());
    assertEquals(1, questProgress.steps().get("gather").progress());

    QuestManager.progressStep(NPC_UUID, QUEST_ID, "gather", 2);
    assertEquals(StepState.COMPLETED, questProgress.steps().get("gather").state());
    assertEquals(StepState.ACTIVE, questProgress.steps().get("turn_in").state());

    QuestManager.progressStep(NPC_UUID, QUEST_ID, "turn_in", 1);
    assertEquals(QuestState.COMPLETED, questProgress.state());
  }

  @Test
  void dependentStepStaysLockedUntilRequirementCompletes() {
    QuestManager.start(NPC_UUID, QUEST_ID);
    QuestProgress questProgress = QuestManager.questProgress(NPC_UUID, QUEST_ID).orElseThrow();

    assertEquals(StepState.LOCKED, questProgress.steps().get("turn_in").state());

    QuestManager.progressStep(NPC_UUID, QUEST_ID, "turn_in", 1);
    assertEquals(0, questProgress.steps().get("turn_in").progress());
  }

  @Test
  void failedQuestRestartsForAnotherLoop() {
    QuestManager.start(NPC_UUID, QUEST_ID);
    QuestManager.progressStep(NPC_UUID, QUEST_ID, "gather", 2);
    QuestManager.fail(NPC_UUID, QUEST_ID);
    QuestProgress questProgress = QuestManager.questProgress(NPC_UUID, QUEST_ID).orElseThrow();
    assertEquals(QuestState.FAILED, questProgress.state());

    QuestManager.start(NPC_UUID, QUEST_ID);

    QuestProgress restarted = QuestManager.questProgress(NPC_UUID, QUEST_ID).orElseThrow();
    assertEquals(QuestState.ACTIVE, restarted.state());
    assertEquals(0, restarted.steps().get("gather").progress());
  }

  @Test
  void completedQuestSurvivesStatePersistenceRoundTrip() {
    QuestManager.start(NPC_UUID, QUEST_ID);
    QuestManager.progressStep(NPC_UUID, QUEST_ID, "gather", 3);
    QuestManager.progressStep(NPC_UUID, QUEST_ID, "turn_in", 1);

    CompoundTag savedState = PlayerStateService.getPlayerDataForSave(NPC_UUID);
    PlayerStateService.markPlayerDataSaved(NPC_UUID);
    PlayerStateService.onPlayerLoggedOut(NPC_UUID);
    PlayerStateService.onPlayerDataLoaded(NPC_UUID, savedState);

    QuestProgress reloaded = QuestManager.questProgress(NPC_UUID, QUEST_ID).orElseThrow();
    assertEquals(QuestState.COMPLETED, reloaded.state());
    assertTrue(reloaded.steps().get("gather").complete());
  }
}
