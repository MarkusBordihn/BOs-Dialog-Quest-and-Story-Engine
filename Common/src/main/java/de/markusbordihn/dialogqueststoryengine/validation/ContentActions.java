/*
 * Copyright 2026 Markus Bordihn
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
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import java.util.Collection;
import net.minecraft.resources.ResourceLocation;

public final class ContentActions {

  private ContentActions() {}

  public static void visitAll(
      Collection<QuestDefinition> quests,
      Collection<DialogDefinition> dialogs,
      Collection<InteractionDefinition> interactions,
      Collection<InteractiveStoryDefinition> interactiveStories,
      ActionVisitor visitor) {
    for (QuestDefinition quest : quests) {
      visit(quest.onComplete(), ContentType.QUEST, quest.id(), "on_complete", visitor);
    }

    for (DialogDefinition dialog : dialogs) {
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        for (DialogChoiceDefinition choice : node.choices()) {
          visit(
              choice.actions(),
              ContentType.DIALOG,
              dialog.id(),
              "nodes." + node.id() + ".choices." + choice.id(),
              visitor);
        }
      }
    }

    for (InteractionDefinition interaction : interactions) {
      visit(
          interaction.actions(), ContentType.INTERACTION, interaction.id(), "actions", visitor);
    }

    for (InteractiveStoryDefinition story : interactiveStories) {
      visit(story.onOpen(), ContentType.INTERACTIVE_STORY, story.id(), "on_open", visitor);
      for (InteractiveStoryChoice choice : story.choices()) {
        visit(
            choice.actions(),
            ContentType.INTERACTIVE_STORY,
            story.id(),
            "choices." + choice.id(),
            visitor);
      }
    }
  }

  private static void visit(
      ActionList actions,
      ContentType contentType,
      ResourceLocation contentId,
      String fieldPath,
      ActionVisitor visitor) {
    for (Action action : actions.actions()) {
      visitor.visit(action, contentType, contentId, fieldPath);
    }
  }

  @FunctionalInterface
  public interface ActionVisitor {

    void visit(
        Action action, ContentType contentType, ResourceLocation contentId, String fieldPath);
  }
}
