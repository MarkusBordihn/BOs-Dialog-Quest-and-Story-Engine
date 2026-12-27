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
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class ClearCommand extends Command {

  private ClearCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("clear")
        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
        .executes(context -> executeAskForConfirmation(context.getSource()))
        .then(
            Commands.literal("confirm").executes(context -> executeClear(context.getSource())));
  }

  private static int executeAskForConfirmation(CommandSourceStack source) {
    int count = InteractionSavedData.get(source.getServer()).size();
    if (count == 0) {
      sendSuccessMessage(source, "There are no interaction mappings to clear.");
      return 1;
    }

    sendFailureMessage(
        source,
        "This removes all "
            + count
            + " interaction mapping(s) of this world. Run /dqse clear confirm to remove them.");
    return 0;
  }

  private static int executeClear(CommandSourceStack source) {
    InteractionSavedData data = InteractionSavedData.get(source.getServer());
    int count = data.size();
    data.clearAll();
    sendSuccessMessage(source, "Cleared " + count + " interaction mapping(s).");
    return 1;
  }
}
