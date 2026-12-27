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

import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.RunCommandAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.RunFunctionAction;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CommandActionValidator implements ContentValidator {

  @Override
  public ContentType contentType() {
    return ContentType.INTERACTION;
  }

  @Override
  public List<ContentIssue> validate() {
    List<ContentIssue> issues = new ArrayList<>();
    ContentActions.visitAll(
        QuestContentRegistry.all(),
        DialogContentRegistry.all(),
        InteractionContentRegistry.all(),
        InteractiveStoryContentRegistry.all(),
        (action, contentType, contentId, fieldPath) ->
            blockedBy(action)
                .ifPresent(
                    details ->
                        issues.add(
                            ContentIssue.of(
                                IssueCode.COMMAND_ACTION_DISABLED,
                                contentType,
                                contentId,
                                contentId.toString(),
                                fieldPath,
                                details))));
    return issues;
  }

  static Optional<Map<String, String>> blockedBy(Action action) {
    if (action instanceof RunCommandAction runCommand) {
      if (!SecurityConfig.isCommandActionsEnabled()) {
        return Optional.of(
            Map.of("command", runCommand.command(), "config", "enable_command_actions"));
      }

      return SecurityConfig.isCommandAllowed(runCommand.command())
          ? Optional.empty()
          : Optional.of(
              Map.of("command", runCommand.command(), "config", "command_action_whitelist"));
    }

    return action instanceof RunFunctionAction runFunction
            && !SecurityConfig.isCommandActionsEnabled()
        ? Optional.of(
            Map.of(
                "function",
                runFunction.function().toString(),
                "config",
                "enable_command_actions"))
        : Optional.empty();
  }
}
