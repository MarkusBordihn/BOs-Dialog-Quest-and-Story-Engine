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
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.AdvancementCondition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.server.ServerAdvancementManager;

final class AdvancementReferenceValidator {

  private AdvancementReferenceValidator() {}

  static List<ContentIssue> validate(ServerAdvancementManager advancements) {
    List<ContentIssue> issues = new ArrayList<>();
    ContentConditions.ConditionVisitor visitor =
        (condition, contentType, contentId, fieldPath) -> {
          if (condition instanceof AdvancementCondition advancementCondition
              && advancements.getAdvancement(advancementCondition.advancementId()) == null) {
            issues.add(
                ContentIssue.of(
                    IssueCode.UNKNOWN_ADVANCEMENT_REFERENCE,
                    contentType,
                    contentId,
                    contentId.toString(),
                    fieldPath,
                    Map.of("advancement", advancementCondition.advancementId().toString())));
          }
        };
    ContentConditions.visitQuests(QuestContentRegistry.all(), visitor);
    ContentConditions.visitDialogs(DialogContentRegistry.all(), visitor);
    ContentConditions.visitInteractions(InteractionContentRegistry.all(), visitor);
    ContentConditions.visitMarkers(MarkerContentRegistry.all(), visitor);
    ContentConditions.visitInteractiveStories(InteractiveStoryContentRegistry.all(), visitor);
    return issues;
  }
}
