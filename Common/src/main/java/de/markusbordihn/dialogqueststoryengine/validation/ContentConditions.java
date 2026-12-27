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

import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeVariant;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.Collection;
import net.minecraft.resources.ResourceLocation;

final class ContentConditions {

  private ContentConditions() {}

  static void visitQuests(Collection<QuestDefinition> quests, ConditionVisitor visitor) {
    for (QuestDefinition quest : quests) {
      quest
          .logic()
          .visibilityCondition()
          .ifPresent(
              visibility ->
                  visit(visibility, ContentType.QUEST, quest.id(), "logic.visibility", visitor));
    }
  }

  static void visitDialogs(Collection<DialogDefinition> dialogs, ConditionVisitor visitor) {
    for (DialogDefinition dialog : dialogs) {
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        String nodePath = "nodes." + node.id();
        visit(node.conditions(), ContentType.DIALOG, dialog.id(), nodePath, visitor);
        for (DialogNodeVariant variant : node.variants()) {
          visit(
              variant.conditions(),
              ContentType.DIALOG,
              dialog.id(),
              nodePath + ".variants",
              visitor);
        }
        for (DialogChoiceDefinition choice : node.choices()) {
          visit(
              choice.conditions(),
              ContentType.DIALOG,
              dialog.id(),
              nodePath + ".choices." + choice.id(),
              visitor);
        }
      }
    }
  }

  static void visitInteractions(
      Collection<InteractionDefinition> interactions, ConditionVisitor visitor) {
    for (InteractionDefinition interaction : interactions) {
      visit(
          interaction.conditions(),
          ContentType.INTERACTION,
          interaction.id(),
          "conditions",
          visitor);
      for (DialogEntry entry : interaction.dialogs()) {
        visit(
            entry.conditions(), ContentType.INTERACTION, interaction.id(), "dialogs", visitor);
      }
    }
  }

  static void visitMarkers(Collection<MarkerDefinition> markers, ConditionVisitor visitor) {
    for (MarkerDefinition marker : markers) {
      visit(
          marker.visibilityConditions(), ContentType.MARKER, marker.id(), "conditions", visitor);
    }
  }

  static void visitInteractiveStories(
      Collection<InteractiveStoryDefinition> stories, ConditionVisitor visitor) {
    for (InteractiveStoryDefinition story : stories) {
      for (InteractiveStoryChoice choice : story.choices()) {
        visit(
            choice.conditions(),
            ContentType.INTERACTIVE_STORY,
            story.id(),
            "choices." + choice.id(),
            visitor);
      }
    }
  }

  private static void visit(
      Condition condition,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      ConditionVisitor visitor) {
    if (condition instanceof ConditionGroup group) {
      group
          .members()
          .forEach(member -> visit(member, contentType, contentId, fieldPath, visitor));
      return;
    }

    visitor.visit(condition, contentType, contentId, fieldPath);
  }

  @FunctionalInterface
  interface ConditionVisitor {

    void visit(
        Condition condition, ContentType contentType, ResourceLocation contentId, String fieldPath);
  }
}
