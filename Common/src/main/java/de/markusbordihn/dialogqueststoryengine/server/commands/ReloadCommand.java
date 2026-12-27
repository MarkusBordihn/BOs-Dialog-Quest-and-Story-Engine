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

package de.markusbordihn.dialogqueststoryengine.server.commands;

import com.mojang.brigadier.builder.ArgumentBuilder;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.validation.ValidationService;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.Pack;

public class ReloadCommand extends Command {

  private ReloadCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("reload")
        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
        .executes(context -> executeReload(context.getSource()));
  }

  private static int executeReload(CommandSourceStack source) {
    MinecraftServer server = source.getServer();
    Collection<String> selectedPackIds =
        server.getPackRepository().getSelectedPacks().stream()
            .map(Pack::getId)
            .collect(Collectors.toList());
    sendInfoMessage(source, "Reloading data packs ...");
    server
        .reloadResources(selectedPackIds)
        .thenRun(() -> reportIssues(source))
        .exceptionally(
            exception -> {
              source.sendFailure(
                  Component.literal("Reload failed: " + exception.getMessage())
                      .withStyle(ChatFormatting.RED));
              return null;
            });
    return 1;
  }

  private static void reportIssues(CommandSourceStack source) {
    ValidationService.validateWithAdvancements(source.getServer());
    List<ContentIssue> issues = ContentIssueTracker.issues();
    long errorCount = ValidateCommand.countIssues(issues, IssueSeverity.ERROR);
    String result =
        "Reloaded data packs with "
            + errorCount
            + " error(s) and "
            + ValidateCommand.countIssues(issues, IssueSeverity.WARNING)
            + " warning(s).";
    if (issues.isEmpty()) {
      sendSuccessMessage(source, result);
      return;
    }

    String resultWithHint = result + " Use '/dqse validate' to list them.";
    if (errorCount > 0) {
      sendFailureMessage(source, resultWithHint);
    } else {
      sendInfoMessage(source, resultWithHint);
    }
  }
}
