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
import de.markusbordihn.dialogqueststoryengine.client.screen.ScreenType;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.OpenOverviewScreenMessage;
import de.markusbordihn.dialogqueststoryengine.server.EditorContentSync;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

public class InteractionsCommand extends Command {

  private InteractionsCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("interactions")
        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
        .executes(context -> executeOpenOverview(context.getSource()))
        .then(
            Commands.literal("reset")
                .executes(
                    context ->
                        executeReset(
                            context.getSource(), context.getSource().getPlayerOrException()))
                .then(
                    Commands.argument("target", EntityArgument.player())
                        .executes(
                            context ->
                                executeReset(
                                    context.getSource(),
                                    EntityArgument.getPlayer(context, "target")))));
  }

  private static int executeReset(CommandSourceStack source, ServerPlayer target) {
    Optional<PlayerState> playerState = PlayerStateService.get(target.getUUID());
    if (playerState.isEmpty()) {
      sendFailureMessage(source, "interactions reset: player state is not loaded.");
      return 0;
    }

    int removedFacts =
        PlayerStateService.removeFactsWithPrefix(
            playerState.get(), FactScope.PLAYER, DialogMemoryKeys.INTERACTION_ONCE_PREFIX);
    sendSuccessMessage(
        source,
        "interactions reset: "
            + removedFacts
            + " once-interaction(s) of "
            + target.getGameProfile().getName()
            + " can run again.");
    return 1;
  }

  private static int executeOpenOverview(CommandSourceStack source) {
    ServerPlayer player = source.getPlayer();
    if (player == null) {
      sendFailureMessage(source, "This command can only be run by a player.");
      return 0;
    }

    EditorContentSync.send(player);
    NetworkHandlerManager.sendToPlayer(
        player, new OpenOverviewScreenMessage(ScreenType.INTERACTIONS));
    return 1;
  }
}
