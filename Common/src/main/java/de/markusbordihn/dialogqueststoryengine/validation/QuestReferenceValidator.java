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

import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.marker.MarkerContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.AdvanceQuestStepAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.CompleteQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.FailQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.StartQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStepStateCondition;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public class QuestReferenceValidator implements ContentValidator {

  @Override
  public ContentType contentType() {
    return ContentType.QUEST;
  }

  @Override
  public List<ContentIssue> validate() {
    return validateContent(
        QuestContentRegistry.all(),
        DialogContentRegistry.all(),
        InteractionContentRegistry.all(),
        MarkerContentRegistry.all(),
        InteractiveStoryContentRegistry.all());
  }

  public static List<ContentIssue> validateContent(
      Collection<QuestDefinition> quests,
      Collection<DialogDefinition> dialogs,
      Collection<InteractionDefinition> interactions,
      Collection<MarkerDefinition> markers,
      Collection<InteractiveStoryDefinition> interactiveStories) {
    Map<ResourceLocation, QuestDefinition> questsById = new LinkedHashMap<>();
    quests.forEach(definition -> questsById.put(definition.id(), definition));

    List<ContentIssue> issues = new ArrayList<>();
    for (QuestDefinition definition : quests) {
      checkActions(
          definition.onComplete(),
          questsById,
          ContentType.QUEST,
          definition.id(),
          "on_complete",
          issues);
    }

    for (DialogDefinition dialog : dialogs) {
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        for (DialogChoiceDefinition choice : node.choices()) {
          String fieldPath = "nodes." + node.id() + ".choices." + choice.id();
          checkActions(
              choice.actions(), questsById, ContentType.DIALOG, dialog.id(), fieldPath, issues);
        }
      }
    }

    for (InteractionDefinition interaction : interactions) {
      checkActions(
          interaction.actions(),
          questsById,
          ContentType.INTERACTION,
          interaction.id(),
          "actions",
          issues);
    }

    for (InteractiveStoryDefinition story : interactiveStories) {
      checkActions(
          story.onOpen(),
          questsById,
          ContentType.INTERACTIVE_STORY,
          story.id(),
          "on_open",
          issues);
      for (InteractiveStoryChoice choice : story.choices()) {
        checkActions(
            choice.actions(),
            questsById,
            ContentType.INTERACTIVE_STORY,
            story.id(),
            "choices." + choice.id(),
            issues);
      }
    }

    ContentConditions.ConditionVisitor visitor =
        (condition, contentType, contentId, fieldPath) ->
            checkCondition(condition, questsById, contentType, contentId, fieldPath, issues);
    ContentConditions.visitDialogs(dialogs, visitor);
    ContentConditions.visitInteractions(interactions, visitor);
    ContentConditions.visitMarkers(markers, visitor);
    ContentConditions.visitInteractiveStories(interactiveStories, visitor);
    return issues;
  }

  private static void checkActions(
      ActionList actionList,
      Map<ResourceLocation, QuestDefinition> questsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    for (Action action : actionList.actions()) {
      if (action instanceof StartQuestAction startQuestAction) {
        checkQuestReference(
            startQuestAction.questId(), questsById, contentType, contentId, fieldPath, issues);
      } else if (action instanceof CompleteQuestAction completeQuestAction) {
        checkQuestReference(
            completeQuestAction.questId(), questsById, contentType, contentId, fieldPath, issues);
      } else if (action instanceof FailQuestAction failQuestAction) {
        checkQuestReference(
            failQuestAction.questId(), questsById, contentType, contentId, fieldPath, issues);
      } else if (action instanceof AdvanceQuestStepAction advanceQuestStepAction) {
        checkStepReference(
            advanceQuestStepAction.questId(),
            advanceQuestStepAction.stepId(),
            questsById,
            contentType,
            contentId,
            fieldPath,
            issues);
      }
    }
  }

  private static void checkCondition(
      Condition condition,
      Map<ResourceLocation, QuestDefinition> questsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    if (condition instanceof QuestStateCondition questStateCondition) {
      checkQuestReference(
          questStateCondition.questId(), questsById, contentType, contentId, fieldPath, issues);
    } else if (condition instanceof QuestStepStateCondition questStepStateCondition) {
      checkStepReference(
          questStepStateCondition.questId(),
          questStepStateCondition.stepId(),
          questsById,
          contentType,
          contentId,
          fieldPath,
          issues);
    }
  }

  private static void checkQuestReference(
      ResourceLocation questId,
      Map<ResourceLocation, QuestDefinition> questsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    if (!questsById.containsKey(questId)) {
      issues.add(
          ContentIssue.of(
              IssueCode.UNKNOWN_QUEST_REFERENCE,
              contentType,
              contentId,
              contentId.toString(),
              fieldPath,
              Map.of("quest", questId.toString())));
    }
  }

  private static void checkStepReference(
      ResourceLocation questId,
      String stepId,
      Map<ResourceLocation, QuestDefinition> questsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    QuestDefinition definition = questsById.get(questId);
    if (definition == null) {
      checkQuestReference(questId, questsById, contentType, contentId, fieldPath, issues);
      return;
    }

    if (!definition.logic().steps().containsKey(stepId)) {
      issues.add(
          ContentIssue.of(
              IssueCode.UNKNOWN_QUEST_STEP_REFERENCE,
              contentType,
              contentId,
              contentId.toString(),
              fieldPath,
              Map.of("quest", questId.toString(), "step", stepId)));
    }
  }
}
