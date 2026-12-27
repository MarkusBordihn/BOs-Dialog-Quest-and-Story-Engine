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

package de.markusbordihn.dialogqueststoryengine.quest.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepEvent;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepTrigger;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.gametest.RandomQuestWorld;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateCodec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuestStepEventsTest {

  private static final ResourceLocation FIRST_QUEST = new ResourceLocation("test", "first");
  private static final ResourceLocation FOLLOW_UP_QUEST = new ResourceLocation("test", "follow_up");
  private static final ResourceLocation OVERWORLD = new ResourceLocation("overworld");
  private static final QuestStepTrigger ZOMBIE_KILLED =
      QuestStepTrigger.entityKilled(new ResourceLocation("zombie"));
  private static final int CHANGES = 1500;
  private static final int CHANGES_PER_RELOAD = 200;
  private static final int CHANGES_PER_RELOG = 350;

  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @BeforeAll
  static void registerStepTypes() {
    BuiltinQuestSteps.register();
  }

  private static QuestDefinition killQuest(ResourceLocation questId) {
    JsonObject json = new JsonObject();
    json.addProperty("entity", "minecraft:zombie");
    RawQuestStep step = new RawQuestStep("step", new ResourceLocation("dqse", "kill_entity"), json);
    return new QuestDefinition(
        questId,
        1,
        NarrativeMetadata.EMPTY,
        new DisplaySection(
            "title", "description", Optional.empty(), Optional.empty(), Optional.empty(), 0),
        new LogicSection(
            Optional.empty(),
            QuestPrerequisites.NONE,
            Map.of("step", step),
            CompletionPolicy.ALL_STEPS,
            true),
        ActionList.EMPTY,
        RewardSection.EMPTY);
  }

  private static List<Set<QuestStepTrigger>> events() {
    return List.of(
        Set.of(ZOMBIE_KILLED, QuestStepTrigger.any(QuestStepEvent.ENTITY_KILLED)),
        Set.of(QuestStepTrigger.itemPickup(Items.OAK_LOG)),
        Set.of(
            QuestStepTrigger.entityInteract(new ResourceLocation("villager")),
            QuestStepTrigger.entityInteract(
                UUID.fromString("550e8400-e29b-41d4-a716-446655440000"))),
        Set.of(
            QuestStepTrigger.blockChange(OVERWORLD, new ChunkPos(1, 0)),
            QuestStepTrigger.blockChange(OVERWORLD)));
  }

  private static List<String> notifiedSteps(
      PlayerState playerState, Set<QuestStepTrigger> triggers) {
    List<String> steps = new ArrayList<>();
    QuestStepEvents.dispatchActiveQuests(
        playerState,
        null,
        triggers,
        (handler, context) -> steps.add(context.questId() + " " + context.step().id()));
    return steps.stream().sorted().toList();
  }

  private static List<String> expectedSteps(
      PlayerState playerState, Set<QuestStepTrigger> triggers) {
    List<String> steps = new ArrayList<>();
    playerState
        .allQuests()
        .forEach(
            (questId, questProgress) -> {
              QuestDefinition definition = QuestContentRegistry.get(questId).orElse(null);
              if (definition == null || questProgress.state() != QuestState.ACTIVE) {
                return;
              }

              for (RawQuestStep step : definition.logic().steps().values()) {
                boolean triggered =
                    Registries.QUEST_STEPS
                        .get(step.type())
                        .filter(
                            handler -> !Collections.disjoint(handler.triggers(step), triggers))
                        .isPresent();
                if (triggered
                    && ActiveQuestSteps.isActive(questProgress.steps().get(step.id()))) {
                  steps.add(questId + " " + step.id());
                }
              }
            });
    return steps.stream().sorted().toList();
  }

  @BeforeEach
  void installQuests() {
    this.registrySnapshot =
        QuestRegistryTestSupport.install(
            Map.of(
                FIRST_QUEST,
                killQuest(FIRST_QUEST),
                FOLLOW_UP_QUEST,
                killQuest(FOLLOW_UP_QUEST)));
  }

  @AfterEach
  void restoreQuests() {
    QuestStepEvents.clearAll();
    QuestRegistryTestSupport.restore(this.registrySnapshot);
  }

  @Test
  void questStartedByAnEventDoesNotReceiveTheSameEvent() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    ActionContext actionContext = ActionContext.ofTest(playerState);
    QuestService.startQuest(actionContext, FIRST_QUEST);
    List<ResourceLocation> notifiedQuests = new ArrayList<>();

    QuestStepEvents.dispatchActiveQuests(
        playerState,
        null,
        Set.of(ZOMBIE_KILLED),
        (handler, context) -> {
          notifiedQuests.add(context.questId());
          QuestService.startQuest(actionContext, FOLLOW_UP_QUEST);
        });

    assertEquals(List.of(FIRST_QUEST), notifiedQuests);
    assertEquals(2, playerState.allQuests().size());
  }

  @Test
  void questCompletedByAnotherQuestDoesNotReceiveTheEvent() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    ActionContext actionContext = ActionContext.ofTest(playerState);
    QuestService.startQuest(actionContext, FIRST_QUEST);
    QuestService.startQuest(actionContext, FOLLOW_UP_QUEST);
    List<ResourceLocation> notifiedQuests = new ArrayList<>();

    QuestStepEvents.dispatchActiveQuests(
        playerState,
        null,
        Set.of(ZOMBIE_KILLED),
        (handler, context) -> {
          notifiedQuests.add(context.questId());
          QuestService.completeQuest(actionContext, FOLLOW_UP_QUEST);
        });

    assertEquals(List.of(FIRST_QUEST), notifiedQuests);
  }

  @ParameterizedTest
  @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10})
  void randomChangesMatchASearchThroughAllQuests(long seed) {
    RandomQuestWorld world = new RandomQuestWorld(seed);
    QuestRegistryTestSupport.restore(world.quests());
    UUID playerUuid = UUID.randomUUID();
    PlayerState playerState = new PlayerState(playerUuid);
    int notifiedSteps = 0;

    for (int i = 1; i <= CHANGES; i++) {
      if (i % CHANGES_PER_RELOAD == 0) {
        QuestRegistryTestSupport.restore(world.quests());
      }
      if (i % CHANGES_PER_RELOG == 0) {
        playerState = PlayerStateCodec.fromNbt(PlayerStateCodec.toNbt(playerState), playerUuid);
      }
      world.change(null, playerState);
      for (Set<QuestStepTrigger> triggers : events()) {
        List<String> steps = notifiedSteps(playerState, triggers);
        assertEquals(expectedSteps(playerState, triggers), steps, "After change " + i);
        notifiedSteps += steps.size();
      }
    }

    assertTrue(notifiedSteps > 0, "Random quests must react to events");
  }
}
