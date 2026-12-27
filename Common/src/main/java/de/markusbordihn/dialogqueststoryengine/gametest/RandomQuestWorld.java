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

package de.markusbordihn.dialogqueststoryengine.gametest;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.PrerequisiteMode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactEqualsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactExistsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStepStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.StoryReadCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.StoryUnlockedCondition;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.StoryProgressService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class RandomQuestWorld {

  private static final int QUEST_COUNT = 40;
  private static final int MAXIMUM_STEPS = 4;
  private static final int FACT_COUNT = 5;
  private static final int STORY_COUNT = 3;
  private static final boolean[] worldStates = new boolean[3];

  private final Random random;

  public RandomQuestWorld(long seed) {
    this.random = new Random(seed);
    Arrays.fill(worldStates, false);
  }

  public Map<ResourceLocation, QuestDefinition> quests() {
    Map<ResourceLocation, QuestDefinition> quests = new LinkedHashMap<>();
    for (int i = 0; i < QUEST_COUNT; i++) {
      quests.put(questId(i), this.quest(i));
    }
    return quests;
  }

  public ConditionGroup conditions() {
    return new ConditionGroup(
        this.random.nextBoolean() ? GroupOperator.ALL : GroupOperator.ANY,
        List.of(this.condition(), this.condition()));
  }

  public void change(ServerPlayer player, PlayerState playerState) {
    ActionContext actionContext =
        player == null
            ? ActionContext.ofTest(playerState)
            : new ActionContext(
                player, playerState, player.server, "random-quest-world", Optional.empty());
    ResourceLocation questId = this.randomQuestId();
    switch (this.random.nextInt(12)) {
      case 0, 1 -> QuestService.startQuest(actionContext, questId);
      case 2 -> QuestService.forceStartQuest(playerState, questId);
      case 3 -> QuestService.completeQuest(actionContext, questId);
      case 4 -> QuestService.failQuest(actionContext, questId);
      case 5 -> QuestService.resetQuest(playerState, questId);
      case 6, 7 ->
          QuestService.progressStep(
              actionContext, questId, this.randomStepId(), 1 + this.random.nextInt(3));
      case 8 ->
          PlayerStateService.setFact(
              playerState,
              FactScope.PLAYER,
              this.randomFact(),
              FactValue.of(this.random.nextBoolean()));
      case 9 -> PlayerStateService.removeFact(playerState, FactScope.PLAYER, this.randomFact());
      case 10 -> this.changeStory(player, playerState);
      default -> {
        int i = this.random.nextInt(worldStates.length);
        worldStates[i] = !worldStates[i];
      }
    }
  }

  private static ResourceLocation questId(int number) {
    return new ResourceLocation("test", "random_quest_" + number);
  }

  private static String stepId(int number) {
    return "step_" + number;
  }

  private void changeStory(ServerPlayer player, PlayerState playerState) {
    if (this.random.nextBoolean()) {
      StoryProgressService.unlock(player, playerState, this.randomStoryId());
    } else {
      StoryProgressService.markRead(player, playerState, this.randomStoryId());
    }
  }

  private QuestDefinition quest(int number) {
    Map<String, RawQuestStep> steps = new LinkedHashMap<>();
    int stepCount = 1 + this.random.nextInt(MAXIMUM_STEPS);
    for (int i = 0; i < stepCount; i++) {
      steps.put(stepId(i), this.step(i));
    }
    return new QuestDefinition(
        questId(number),
        1,
        NarrativeMetadata.EMPTY,
        new DisplaySection(
            "title." + this.random.nextInt(3),
            "description",
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            number),
        new LogicSection(
            this.random.nextInt(4) == 0 ? Optional.empty() : Optional.of(this.visibility()),
            this.prerequisites(number),
            steps,
            this.random.nextInt(3) == 0 ? CompletionPolicy.ANY_STEP : CompletionPolicy.ALL_STEPS,
            this.random.nextBoolean()),
        new ActionList(List.of(this.completionAction())),
        RewardSection.EMPTY);
  }

  private RawQuestStep step(int number) {
    JsonObject json = new JsonObject();
    json.addProperty("count", 1 + this.random.nextInt(3));
    String type =
        switch (this.random.nextInt(5)) {
          case 0 -> {
            json.addProperty("entity", this.oneOf("minecraft:zombie", "minecraft:pig"));
            yield "dqse:kill_entity";
          }
          case 1 -> {
            json.addProperty("item", this.oneOf("minecraft:oak_log", "minecraft:stone"));
            yield "dqse:collect_item";
          }
          case 2 -> {
            json.addProperty(
                "target",
                this.oneOf("minecraft:villager", "550e8400-e29b-41d4-a716-446655440000"));
            yield "dqse:interact_entity";
          }
          case 3 -> {
            json.addProperty("dimension", "minecraft:overworld");
            json.addProperty("x", this.random.nextInt(40));
            json.addProperty("y", 64);
            json.addProperty("z", 0);
            json.addProperty("radius", this.random.nextInt(2) == 0 ? 5 : 100);
            yield "dqse:location";
          }
          default -> "dqse:manual";
        };
    List<String> requires =
        number > 0 && this.random.nextBoolean() ? List.of(stepId(number - 1)) : List.of();
    return new RawQuestStep(
        stepId(number), new ResourceLocation(type), Optional.empty(), requires, json);
  }

  private QuestPrerequisites prerequisites(int number) {
    if (number == 0 || this.random.nextBoolean()) {
      return QuestPrerequisites.NONE;
    }

    List<ResourceLocation> prerequisites = new ArrayList<>();
    prerequisites.add(questId(this.random.nextInt(number)));
    if (this.random.nextBoolean()) {
      prerequisites.add(new ResourceLocation("test", "missing"));
      prerequisites.add(questId(number - 1));
    }
    return new QuestPrerequisites(
        this.random.nextBoolean() ? PrerequisiteMode.ALL : PrerequisiteMode.ANY,
        prerequisites.stream().distinct().toList());
  }

  private Action completionAction() {
    String fact = this.randomFact();
    ResourceLocation questId = this.randomQuestId();
    return switch (this.random.nextInt(4)) {
      case 0 ->
          actionContext ->
              PlayerStateService.setFact(
                  actionContext.playerState(), FactScope.PLAYER, fact, FactValue.of(true));
      case 1 -> actionContext -> QuestService.startQuest(actionContext, questId);
      case 2 -> actionContext -> QuestService.resetQuest(actionContext.playerState(), questId);
      default -> Action.NOOP;
    };
  }

  private Condition visibility() {
    return this.random.nextInt(3) == 0 ? this.conditions() : this.condition();
  }

  private Condition condition() {
    String fact = this.randomFact();
    return switch (this.random.nextInt(9)) {
      case 0 -> new FactExistsCondition(FactScope.PLAYER, fact);
      case 1 ->
          new FactEqualsCondition(
              FactScope.PLAYER, fact, FactValue.of(this.random.nextBoolean()));
      case 2 -> new QuestStateCondition(this.randomQuestId(), this.oneOf(QuestState.values()));
      case 3 ->
          new QuestStepStateCondition(
              this.randomQuestId(), this.randomStepId(), this.oneOf(StepState.values()));
      case 4 -> new StoryUnlockedCondition(this.randomStoryId());
      case 5 -> new StoryReadCondition(this.randomStoryId());
      case 6 -> new WorldState(this.random.nextInt(worldStates.length));
      case 7 -> conditionContext -> conditionContext.playerState().allQuests().size() % 2 == 0;
      default -> conditionContext -> true;
    };
  }

  private ResourceLocation randomQuestId() {
    return questId(this.random.nextInt(QUEST_COUNT));
  }

  private ResourceLocation randomStoryId() {
    return new ResourceLocation("test", "random_story_" + this.random.nextInt(STORY_COUNT));
  }

  private String randomStepId() {
    return stepId(this.random.nextInt(MAXIMUM_STEPS));
  }

  private String randomFact() {
    return "test.random_fact_" + this.random.nextInt(FACT_COUNT);
  }

  @SafeVarargs
  private <T> T oneOf(T... values) {
    return values[this.random.nextInt(values.length)];
  }

  private record WorldState(int number) implements WorldStateCondition {

    @Override
    public boolean evaluate(ConditionContext conditionContext) {
      return worldStates[this.number];
    }
  }
}
