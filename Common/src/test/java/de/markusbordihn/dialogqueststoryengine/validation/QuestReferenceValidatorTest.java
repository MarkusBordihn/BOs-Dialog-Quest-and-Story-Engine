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

package de.markusbordihn.dialogqueststoryengine.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.AdvanceQuestStepAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.StartQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStateCondition;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class QuestReferenceValidatorTest {

  private static final ResourceLocation KNOWN_QUEST = new ResourceLocation("test", "known_quest");
  private static final ResourceLocation UNKNOWN_QUEST =
      new ResourceLocation("test", "unknown_quest");
  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "dialog");
  private static final ResourceLocation INTERACTION_ID =
      new ResourceLocation("test", "interaction");
  private static final ResourceLocation MARKER_ID = new ResourceLocation("test", "marker");
  private static final ResourceLocation STORY_ID = new ResourceLocation("test", "story");

  private static QuestDefinition knownQuest() {
    Map<String, RawQuestStep> steps = new LinkedHashMap<>();
    steps.put(
        "turn_in",
        new RawQuestStep(
            "turn_in",
            new ResourceLocation("dqse", "manual"),
            JsonParser.parseString("{\"type\":\"dqse:manual\"}").getAsJsonObject()));
    return new QuestDefinition(
        KNOWN_QUEST,
        1,
        NarrativeMetadata.EMPTY,
        new DisplaySection(
            "title", "description", Optional.empty(), Optional.empty(), Optional.empty(), 0),
        new LogicSection(
            Optional.empty(), QuestPrerequisites.NONE, steps, CompletionPolicy.ALL_STEPS, true),
        ActionList.EMPTY,
        RewardSection.EMPTY);
  }

  private static DialogDefinition dialogWithChoice(Condition condition, Action... actions) {
    ConditionGroup conditions =
        condition != null
            ? new ConditionGroup(GroupOperator.ALL, List.of(condition))
            : ConditionGroup.ALWAYS_TRUE;
    DialogChoiceDefinition choice =
        new DialogChoiceDefinition(
            "choice",
            "label",
            conditions,
            new ActionList(List.of(actions)),
            Optional.empty(),
            true,
            false);
    DialogNodeDefinition node =
        new DialogNodeDefinition("start", "speaker", "text", List.of(choice));
    return new DialogDefinition(DIALOG_ID, 1, "start", Map.of("start", node));
  }

  private static InteractionDefinition interactionWithActions(Action... actions) {
    return new InteractionDefinition(
        INTERACTION_ID,
        1,
        InteractionEventType.ON_ITEM_USE,
        InteractionBinding.UnboundBinding.INSTANCE,
        ConditionGroup.ALWAYS_TRUE,
        new ActionList(List.of(actions)),
        false);
  }

  private static MarkerDefinition markerWithCondition(Condition condition) {
    return new MarkerDefinition(
        MARKER_ID,
        1,
        new ResourceLocation("test", "item"),
        new MarkerTarget.EntityTypeTarget(new ResourceLocation("minecraft", "villager")),
        MarkerAppearance.DEFAULT,
        Optional.empty(),
        new ConditionGroup(GroupOperator.ALL, List.of(condition)),
        MarkerSource.DATAPACK);
  }

  @Test
  void validReferencesProduceNoIssues() {
    List<ContentIssue> issues =
        QuestReferenceValidator.validateContent(
            List.of(knownQuest()),
            List.of(
                dialogWithChoice(
                    new QuestStateCondition(KNOWN_QUEST, QuestState.NOT_STARTED),
                    new StartQuestAction(KNOWN_QUEST),
                    new AdvanceQuestStepAction(KNOWN_QUEST, "turn_in", 1))),
            List.of(interactionWithActions(new StartQuestAction(KNOWN_QUEST))),
            List.of(markerWithCondition(new QuestStateCondition(KNOWN_QUEST, QuestState.ACTIVE))),
            List.of());

    assertTrue(issues.isEmpty(), () -> "Unexpected issues: " + issues);
  }

  @Test
  void unknownQuestInActionIsReported() {
    List<ContentIssue> issues =
        QuestReferenceValidator.validateContent(
            List.of(knownQuest()),
            List.of(),
            List.of(interactionWithActions(new StartQuestAction(UNKNOWN_QUEST))),
            List.of(),
            List.of());

    assertEquals(1, issues.size());
    assertEquals(IssueCode.UNKNOWN_QUEST_REFERENCE, issues.get(0).code());
  }

  @Test
  void unknownStepInAdvanceActionIsReported() {
    List<ContentIssue> issues =
        QuestReferenceValidator.validateContent(
            List.of(knownQuest()),
            List.of(
                dialogWithChoice(null, new AdvanceQuestStepAction(KNOWN_QUEST, "wrong_step", 1))),
            List.of(),
            List.of(),
            List.of());

    assertEquals(1, issues.size());
    assertEquals(IssueCode.UNKNOWN_QUEST_STEP_REFERENCE, issues.get(0).code());
  }

  @Test
  void unknownQuestInConditionIsReported() {
    List<ContentIssue> issues =
        QuestReferenceValidator.validateContent(
            List.of(knownQuest()),
            List.of(
                dialogWithChoice(
                    new QuestStateCondition(UNKNOWN_QUEST, QuestState.COMPLETED),
                    new StartQuestAction(KNOWN_QUEST))),
            List.of(),
            List.of(),
            List.of());

    assertEquals(1, issues.size());
    assertEquals(IssueCode.UNKNOWN_QUEST_REFERENCE, issues.get(0).code());
  }

  @Test
  void unknownQuestInMarkersAndInteractiveStoriesIsReported() {
    Condition unknownQuestCondition = new QuestStateCondition(UNKNOWN_QUEST, QuestState.ACTIVE);
    ActionList unknownQuestActions =
        new ActionList(List.of(new StartQuestAction(UNKNOWN_QUEST)));
    InteractiveStoryDefinition story =
        new InteractiveStoryDefinition(
            STORY_ID,
            1,
            STORY_ID,
            unknownQuestActions,
            List.of(
                new InteractiveStoryChoice(
                    "choice",
                    "label",
                    new ConditionGroup(GroupOperator.ALL, List.of(unknownQuestCondition)),
                    unknownQuestActions)));

    List<ContentIssue> issues =
        QuestReferenceValidator.validateContent(
            List.of(),
            List.of(),
            List.of(),
            List.of(markerWithCondition(unknownQuestCondition)),
            List.of(story));

    assertEquals(
        List.of(
            ContentType.INTERACTIVE_STORY,
            ContentType.INTERACTIVE_STORY,
            ContentType.MARKER,
            ContentType.INTERACTIVE_STORY),
        issues.stream().map(ContentIssue::contentType).toList());
  }
}
