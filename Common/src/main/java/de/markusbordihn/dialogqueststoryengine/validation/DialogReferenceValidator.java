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
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogChoiceSelectedCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogNodeVisitedCondition;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

public final class DialogReferenceValidator implements ContentValidator {

  @Override
  public ContentType contentType() {
    return ContentType.DIALOG;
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
    Map<ResourceLocation, DialogDefinition> dialogsById = new HashMap<>();
    dialogs.forEach(dialog -> dialogsById.put(dialog.id(), dialog));

    List<ContentIssue> issues = new ArrayList<>();
    ContentConditions.ConditionVisitor visitor =
        (condition, contentType, contentId, fieldPath) -> {
          if (condition instanceof DialogNodeVisitedCondition visited) {
            findNode(
                visited.dialogId(),
                visited.nodeId(),
                dialogsById,
                contentType,
                contentId,
                fieldPath,
                issues);
          } else if (condition instanceof DialogChoiceSelectedCondition selected) {
            checkChoice(selected, dialogsById, contentType, contentId, fieldPath, issues);
          }
        };
    ContentConditions.visitQuests(quests, visitor);
    ContentConditions.visitDialogs(dialogs, visitor);
    ContentConditions.visitInteractions(interactions, visitor);
    ContentConditions.visitMarkers(markers, visitor);
    ContentConditions.visitInteractiveStories(interactiveStories, visitor);

    for (InteractionDefinition interaction : interactions) {
      for (DialogEntry entry : interaction.dialogs()) {
        findDialog(
            entry.dialogId(),
            dialogsById,
            ContentType.INTERACTION,
            interaction.id(),
            "dialogs",
            issues);
      }
    }

    ContentActions.visitAll(
        quests,
        dialogs,
        interactions,
        interactiveStories,
        (action, contentType, contentId, fieldPath) -> {
          if (action instanceof OpenDialogAction openDialog) {
            findDialog(
                openDialog.dialogId(), dialogsById, contentType, contentId, fieldPath, issues);
          }
        });
    return issues;
  }

  private static void checkChoice(
      DialogChoiceSelectedCondition condition,
      Map<ResourceLocation, DialogDefinition> dialogsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    Optional<DialogNodeDefinition> node =
        findNode(
            condition.dialogId(),
            condition.nodeId(),
            dialogsById,
            contentType,
            contentId,
            fieldPath,
            issues);
    if (node.isEmpty()) {
      return;
    }

    Optional<DialogChoiceDefinition> choice =
        node.get().choices().stream()
            .filter(candidate -> candidate.id().equals(condition.choiceId()))
            .findFirst();
    if (choice.isPresent() && choice.get().once()) {
      return;
    }

    issues.add(
        issue(
            choice.isEmpty()
                ? IssueCode.UNKNOWN_DIALOG_CHOICE_REFERENCE
                : IssueCode.DIALOG_CHOICE_NOT_REMEMBERED,
            contentType,
            contentId,
            fieldPath,
            Map.of(
                "dialog",
                condition.dialogId().toString(),
                "node",
                condition.nodeId(),
                "choice",
                condition.choiceId())));
  }

  private static Optional<DialogNodeDefinition> findNode(
      ResourceLocation dialogId,
      String nodeId,
      Map<ResourceLocation, DialogDefinition> dialogsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    Optional<DialogDefinition> dialog =
        findDialog(dialogId, dialogsById, contentType, contentId, fieldPath, issues);
    if (dialog.isEmpty()) {
      return Optional.empty();
    }

    DialogNodeDefinition node = dialog.get().nodes().get(nodeId);
    if (node == null) {
      issues.add(
          issue(
              IssueCode.UNKNOWN_DIALOG_NODE_REFERENCE,
              contentType,
              contentId,
              fieldPath,
              Map.of("dialog", dialogId.toString(), "node", nodeId)));
    }
    return Optional.ofNullable(node);
  }

  private static Optional<DialogDefinition> findDialog(
      ResourceLocation dialogId,
      Map<ResourceLocation, DialogDefinition> dialogsById,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      List<ContentIssue> issues) {
    DialogDefinition dialog = dialogsById.get(dialogId);
    if (dialog == null) {
      issues.add(
          issue(
              IssueCode.UNKNOWN_DIALOG_REFERENCE,
              contentType,
              contentId,
              fieldPath,
              Map.of("dialog", dialogId.toString())));
    }
    return Optional.ofNullable(dialog);
  }

  private static ContentIssue issue(
      IssueCode code,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      Map<String, String> details) {
    return ContentIssue.of(
        code, contentType, contentId, contentId.toString(), fieldPath, details);
  }
}
