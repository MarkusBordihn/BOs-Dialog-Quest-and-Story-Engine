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

package de.markusbordihn.dialogqueststoryengine.quest.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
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
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.AdvanceQuestStepAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.FailQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenStoryAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.SetFactAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.StartQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactEqualsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStepStateCondition;
import de.markusbordihn.dialogqueststoryengine.quest.simulation.QuestChainSimulator.QuestOutcome;
import de.markusbordihn.dialogqueststoryengine.quest.simulation.QuestChainSimulator.QuestSimulationResult;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuestChainSimulatorTest {

  private static final ResourceLocation INTRO_QUEST = new ResourceLocation("test", "chain_intro");
  private static final ResourceLocation FINALE_QUEST = new ResourceLocation("test", "chain_finale");
  private static final ResourceLocation GUIDE_DIALOG = new ResourceLocation("test", "guide");
  private static final ResourceLocation COURIER_DIALOG = new ResourceLocation("test", "courier");
  private static final ResourceLocation GUIDE_STORY = new ResourceLocation("test", "guide_story");

  private static QuestDefinition quest(
      ResourceLocation questId, QuestPrerequisites prerequisites, RawQuestStep... steps) {
    Map<String, RawQuestStep> stepMap = new LinkedHashMap<>();
    for (RawQuestStep step : steps) {
      stepMap.put(step.id(), step);
    }
    return new QuestDefinition(
        questId,
        1,
        NarrativeMetadata.EMPTY,
        new DisplaySection(
            "title", "description", Optional.empty(), Optional.empty(), Optional.empty(), 0),
        new LogicSection(
            Optional.empty(), prerequisites, stepMap, CompletionPolicy.ALL_STEPS, true),
        ActionList.EMPTY,
        RewardSection.EMPTY);
  }

  private static RawQuestStep manualStep(String stepId) {
    return new RawQuestStep(
        stepId,
        new ResourceLocation("dqse", "manual"),
        JsonParser.parseString("{\"type\":\"dqse:manual\"}").getAsJsonObject());
  }

  private static RawQuestStep collectStep(String stepId) {
    return new RawQuestStep(
        stepId,
        new ResourceLocation("dqse", "collect_item"),
        JsonParser.parseString(
                "{\"type\":\"dqse:collect_item\",\"item\":\"minecraft:paper\",\"count\":3}")
            .getAsJsonObject());
  }

  private static DialogDefinition dialog(
      ResourceLocation dialogId, DialogChoiceDefinition... choices) {
    DialogNodeDefinition startNode =
        new DialogNodeDefinition("start", "speaker", "text", List.of(choices));
    return new DialogDefinition(dialogId, 1, "start", Map.of("start", startNode));
  }

  private static DialogChoiceDefinition choice(
      String choiceId, Condition condition, Action... actions) {
    ConditionGroup conditions =
        condition != null
            ? new ConditionGroup(GroupOperator.ALL, List.of(condition))
            : ConditionGroup.ALWAYS_TRUE;
    return new DialogChoiceDefinition(
        choiceId, "label", conditions, new ActionList(List.of(actions)), Optional.empty(), true,
        false);
  }

  private static InteractionDefinition dialogOpener(String path, ResourceLocation dialogId) {
    return new InteractionDefinition(
        new ResourceLocation("test", path),
        1,
        InteractionEventType.ON_ITEM_USE,
        InteractionBinding.UnboundBinding.INSTANCE,
        ConditionGroup.ALWAYS_TRUE,
        new ActionList(List.of(new OpenDialogAction(dialogId))),
        false);
  }

  private static Map<ResourceLocation, QuestSimulationResult> simulate(
      List<QuestDefinition> quests,
      List<DialogDefinition> dialogs,
      List<InteractionDefinition> interactions) {
    return QuestChainSimulator.simulate(quests, dialogs, interactions, List.of());
  }

  @Test
  void multiNpcChainCompletes() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));
    QuestDefinition finale =
        quest(
            FINALE_QUEST,
            new QuestPrerequisites(QuestPrerequisites.NONE.mode(), List.of(INTRO_QUEST)),
            collectStep("gather"),
            manualStep("report"));

    DialogDefinition guide =
        dialog(GUIDE_DIALOG, choice("start_intro", null, new StartQuestAction(INTRO_QUEST)));
    DialogDefinition courier =
        dialog(
            COURIER_DIALOG,
            choice(
                "advance_visit",
                new QuestStepStateCondition(INTRO_QUEST, "visit", StepState.ACTIVE),
                new AdvanceQuestStepAction(INTRO_QUEST, "visit", 1)),
            choice("start_finale", null, new StartQuestAction(FINALE_QUEST)),
            choice(
                "advance_report",
                new QuestStepStateCondition(FINALE_QUEST, "report", StepState.ACTIVE),
                new AdvanceQuestStepAction(FINALE_QUEST, "report", 1)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(
            List.of(intro, finale),
            List.of(guide, courier),
            List.of(
                dialogOpener("open_guide", GUIDE_DIALOG),
                dialogOpener("open_courier", COURIER_DIALOG)));

    assertEquals(QuestOutcome.COMPLETED, results.get(INTRO_QUEST).outcome());
    assertEquals(QuestOutcome.COMPLETED, results.get(FINALE_QUEST).outcome());
  }

  @Test
  void manualStepWithoutAdvancerReportsStuckStep() {
    QuestDefinition intro =
        quest(INTRO_QUEST, QuestPrerequisites.NONE, collectStep("gather"), manualStep("orphan"));
    DialogDefinition guide =
        dialog(GUIDE_DIALOG, choice("start_intro", null, new StartQuestAction(INTRO_QUEST)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(
            List.of(intro), List.of(guide), List.of(dialogOpener("open_guide", GUIDE_DIALOG)));

    assertEquals(QuestOutcome.STUCK, results.get(INTRO_QUEST).outcome());
    assertEquals(List.of("orphan"), results.get(INTRO_QUEST).incompleteSteps());
  }

  @Test
  void questWithoutStarterIsNeverStarted() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(List.of(intro), List.of(), List.of());

    assertEquals(QuestOutcome.NEVER_STARTED, results.get(INTRO_QUEST).outcome());
  }

  @Test
  void blockedPrerequisiteKeepsFollowUpQuestUnstarted() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));
    QuestDefinition finale =
        quest(
            FINALE_QUEST,
            new QuestPrerequisites(QuestPrerequisites.NONE.mode(), List.of(INTRO_QUEST)),
            manualStep("report"));
    DialogDefinition courier =
        dialog(COURIER_DIALOG, choice("start_finale", null, new StartQuestAction(FINALE_QUEST)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(
            List.of(intro, finale),
            List.of(courier),
            List.of(dialogOpener("open_courier", COURIER_DIALOG)));

    assertEquals(QuestOutcome.NEVER_STARTED, results.get(INTRO_QUEST).outcome());
    assertEquals(QuestOutcome.NEVER_STARTED, results.get(FINALE_QUEST).outcome());
  }

  @Test
  void factGateUnlocksAcrossRounds() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));
    DialogDefinition guide =
        dialog(
            GUIDE_DIALOG,
            choice(
                "learn_secret",
                null,
                new SetFactAction(FactScope.PLAYER, "secret_known", FactValue.of(true))));
    DialogDefinition courier =
        dialog(
            COURIER_DIALOG,
            choice(
                "start_intro",
                new FactEqualsCondition(FactScope.PLAYER, "secret_known", FactValue.of(true)),
                new StartQuestAction(INTRO_QUEST)),
            choice(
                "advance_visit",
                new QuestStepStateCondition(INTRO_QUEST, "visit", StepState.ACTIVE),
                new AdvanceQuestStepAction(INTRO_QUEST, "visit", 1)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(
            List.of(intro),
            List.of(guide, courier),
            List.of(
                dialogOpener("open_guide", GUIDE_DIALOG),
                dialogOpener("open_courier", COURIER_DIALOG)));

    assertEquals(QuestOutcome.COMPLETED, results.get(INTRO_QUEST).outcome());
  }

  @Test
  void questIsReachedThroughInteractionDialogsAndFallbackNodes() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));
    Condition visitIsActive =
        new QuestStepStateCondition(INTRO_QUEST, "visit", StepState.ACTIVE);
    DialogNodeDefinition reportNode =
        new DialogNodeDefinition(
            "start",
            "speaker",
            "text",
            List.of(
                choice(
                    "advance_visit", null, new AdvanceQuestStepAction(INTRO_QUEST, "visit", 1))),
            DialogPresentation.EMPTY,
            new ConditionGroup(GroupOperator.ALL, List.of(visitIsActive)),
            Optional.of("offer"),
            List.of());
    DialogNodeDefinition offerNode =
        new DialogNodeDefinition(
            "offer",
            "speaker",
            "text",
            List.of(choice("start_intro", null, new StartQuestAction(INTRO_QUEST))));
    DialogDefinition guide =
        new DialogDefinition(
            GUIDE_DIALOG, 1, "start", Map.of("start", reportNode, "offer", offerNode));
    InteractionDefinition router =
        new InteractionDefinition(
            new ResourceLocation("test", "router"),
            1,
            InteractionEventType.ON_ITEM_USE,
            InteractionBinding.UnboundBinding.INSTANCE,
            ConditionGroup.ALWAYS_TRUE,
            ActionList.EMPTY,
            false,
            List.of(new DialogEntry(GUIDE_DIALOG, ConditionGroup.ALWAYS_TRUE, 0)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(List.of(intro), List.of(guide), List.of(router));

    assertEquals(QuestOutcome.COMPLETED, results.get(INTRO_QUEST).outcome());
  }

  private static QuestOutcome outcomeOfQuestStartedBehind(
      Condition condition, Action... otherActions) {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, collectStep("gather"));
    QuestDefinition finale = quest(FINALE_QUEST, QuestPrerequisites.NONE, collectStep("gather"));
    DialogDefinition guide =
        dialog(
            GUIDE_DIALOG,
            choice("start_finale", condition, new StartQuestAction(FINALE_QUEST)),
            choice("other", null, otherActions));
    return simulate(
            List.of(intro, finale),
            List.of(guide),
            List.of(dialogOpener("open_guide", GUIDE_DIALOG)))
        .get(FINALE_QUEST)
        .outcome();
  }

  @Test
  void everyReachedQuestStateOpensItsConditions() {
    Action startIntro = new StartQuestAction(INTRO_QUEST);
    for (QuestState state : List.of(QuestState.ACTIVE, QuestState.COMPLETED)) {
      Condition introState = new QuestStateCondition(INTRO_QUEST, state);
      assertEquals(
          QuestOutcome.COMPLETED, outcomeOfQuestStartedBehind(introState, startIntro));
      assertEquals(QuestOutcome.NEVER_STARTED, outcomeOfQuestStartedBehind(introState));
    }

    Condition introFailed = new QuestStateCondition(INTRO_QUEST, QuestState.FAILED);
    assertEquals(
        QuestOutcome.COMPLETED,
        outcomeOfQuestStartedBehind(
            introFailed, startIntro, new FailQuestAction(INTRO_QUEST)));
    assertEquals(
        QuestOutcome.NEVER_STARTED, outcomeOfQuestStartedBehind(introFailed, startIntro));
  }

  @Test
  void everyFactValueSetByContentCounts() {
    Condition firstChapter =
        new FactEqualsCondition(FactScope.PLAYER, "chapter", FactValue.of(1L));
    Action setFirst = new SetFactAction(FactScope.PLAYER, "chapter", FactValue.of(1L));
    Action setSecond = new SetFactAction(FactScope.PLAYER, "chapter", FactValue.of(2L));

    assertEquals(
        QuestOutcome.COMPLETED,
        outcomeOfQuestStartedBehind(firstChapter, setFirst, setSecond));
    assertEquals(
        QuestOutcome.NEVER_STARTED, outcomeOfQuestStartedBehind(firstChapter, setSecond));
  }

  private static InteractiveStoryChoice storyChoice(
      String choiceId, Condition condition, Action... actions) {
    return new InteractiveStoryChoice(
        choiceId,
        "label",
        new ConditionGroup(GroupOperator.ALL, List.of(condition)),
        new ActionList(List.of(actions)));
  }

  private static Map<ResourceLocation, QuestSimulationResult> simulateGuideStory(
      Action openerAction, InteractiveStoryChoice... choices) {
    InteractiveStoryDefinition story =
        new InteractiveStoryDefinition(
            GUIDE_STORY,
            1,
            GUIDE_STORY,
            new ActionList(List.of(new StartQuestAction(INTRO_QUEST))),
            List.of(choices));
    return QuestChainSimulator.simulate(
        List.of(
            quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit")),
            quest(FINALE_QUEST, QuestPrerequisites.NONE, collectStep("gather"))),
        List.of(dialog(GUIDE_DIALOG, choice("open", null, openerAction))),
        List.of(dialogOpener("open_guide", GUIDE_DIALOG)),
        List.of(story));
  }

  @Test
  void openedStoryRunsItsActionsAndChoices() {
    Map<ResourceLocation, QuestSimulationResult> results =
        simulateGuideStory(
            new OpenStoryAction(GUIDE_STORY),
            storyChoice(
                "start_finale",
                new QuestStateCondition(INTRO_QUEST, QuestState.COMPLETED),
                new StartQuestAction(FINALE_QUEST)),
            storyChoice(
                "advance_visit",
                new QuestStepStateCondition(INTRO_QUEST, "visit", StepState.ACTIVE),
                new AdvanceQuestStepAction(INTRO_QUEST, "visit", 1)));

    assertEquals(QuestOutcome.COMPLETED, results.get(INTRO_QUEST).outcome());
    assertEquals(QuestOutcome.COMPLETED, results.get(FINALE_QUEST).outcome());
  }

  @Test
  void unreachableStoryPartsDoNotStartQuests() {
    InteractiveStoryChoice startFinale =
        storyChoice(
            "start_finale",
            new QuestStateCondition(INTRO_QUEST, QuestState.COMPLETED),
            new StartQuestAction(FINALE_QUEST));

    Map<ResourceLocation, QuestSimulationResult> openedResults =
        simulateGuideStory(new OpenStoryAction(GUIDE_STORY), startFinale);
    assertEquals(QuestOutcome.STUCK, openedResults.get(INTRO_QUEST).outcome());
    assertEquals(QuestOutcome.NEVER_STARTED, openedResults.get(FINALE_QUEST).outcome());

    assertEquals(
        QuestOutcome.NEVER_STARTED,
        simulateGuideStory(new OpenDialogAction(COURIER_DIALOG), startFinale)
            .get(INTRO_QUEST)
            .outcome());
  }

  @Test
  void factValuesSetByStoriesCount() {
    Action setSecondChapter =
        new SetFactAction(FactScope.PLAYER, "chapter", FactValue.of(2L));
    InteractiveStoryChoice startFinaleInFirstChapter =
        storyChoice(
            "start_finale",
            new FactEqualsCondition(FactScope.PLAYER, "chapter", FactValue.of(1L)),
            new StartQuestAction(FINALE_QUEST));

    assertEquals(
        QuestOutcome.NEVER_STARTED,
        simulateGuideStory(
                new OpenStoryAction(GUIDE_STORY),
                startFinaleInFirstChapter,
                storyChoice("read", context -> true, setSecondChapter))
            .get(FINALE_QUEST)
            .outcome());
  }

  @Test
  void onlyUnusableConditionsStayClosed() {
    assertEquals(QuestOutcome.COMPLETED, outcomeOfQuestStartedBehind(context -> false));
    assertEquals(QuestOutcome.NEVER_STARTED, outcomeOfQuestStartedBehind(Condition.NEVER));
  }

  private static Map<ResourceLocation, QuestSimulationResult> simulateLinearChain(int length) {
    List<QuestDefinition> quests = new ArrayList<>();
    List<DialogChoiceDefinition> choices = new ArrayList<>();
    QuestPrerequisites prerequisites = QuestPrerequisites.NONE;
    for (int i = 0; i < length; i++) {
      ResourceLocation questId = new ResourceLocation("test", "linear_" + i);
      quests.add(quest(questId, prerequisites, collectStep("gather")));
      choices.add(choice("start_" + i, null, new StartQuestAction(questId)));
      prerequisites =
          new QuestPrerequisites(QuestPrerequisites.NONE.mode(), List.of(questId));
    }
    return simulate(
        quests,
        List.of(dialog(GUIDE_DIALOG, choices.toArray(DialogChoiceDefinition[]::new))),
        List.of(dialogOpener("open_guide", GUIDE_DIALOG)));
  }

  @ParameterizedTest
  @ValueSource(ints = {60, 100, 5000})
  void linearChainCompletesAtAnyLength(int length) {
    Map<ResourceLocation, QuestSimulationResult> results =
        assertTimeout(Duration.ofSeconds(5), () -> simulateLinearChain(length));

    assertEquals(
        length,
        results.values().stream()
            .filter(result -> result.outcome() == QuestOutcome.COMPLETED)
            .count());
  }

  @Test
  void unsetFactConditionIsTreatedAsExternallySettable() {
    QuestDefinition intro = quest(INTRO_QUEST, QuestPrerequisites.NONE, manualStep("visit"));
    DialogDefinition guide =
        dialog(
            GUIDE_DIALOG,
            choice(
                "start_intro",
                new FactEqualsCondition(FactScope.PLAYER, "external.flag", FactValue.of(true)),
                new StartQuestAction(INTRO_QUEST)),
            choice(
                "advance_visit",
                new QuestStepStateCondition(INTRO_QUEST, "visit", StepState.ACTIVE),
                new AdvanceQuestStepAction(INTRO_QUEST, "visit", 1)));

    Map<ResourceLocation, QuestSimulationResult> results =
        simulate(
            List.of(intro), List.of(guide), List.of(dialogOpener("open_guide", GUIDE_DIALOG)));

    assertEquals(QuestOutcome.COMPLETED, results.get(INTRO_QUEST).outcome());
  }
}
