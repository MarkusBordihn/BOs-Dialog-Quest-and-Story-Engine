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

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.session.DialogMemory;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

public class FactCommand extends Command {

  private static final SuggestionProvider<CommandSourceStack> AUTHORED_FACT_KEYS =
      (context, builder) -> {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
          return builder.buildFuture();
        }

        return SharedSuggestionProvider.suggest(
            PlayerStateService.get(player.getUUID()).stream()
                .flatMap(state -> state.factsForScope(FactScope.PLAYER).keySet().stream())
                .filter(key -> !key.startsWith(DialogMemoryKeys.INTERNAL_PREFIX))
                .map(StringArgumentType::escapeIfRequired),
            builder);
      };

  private FactCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("fact")
        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
        .then(
            Commands.literal("set")
                .then(
                    Commands.argument("key", StringArgumentType.string())
                        .then(
                            Commands.argument("value", StringArgumentType.greedyString())
                                .executes(
                                    context ->
                                        executeSet(
                                            context.getSource(),
                                            StringArgumentType.getString(context, "key"),
                                            StringArgumentType.getString(context, "value"))))))
        .then(
            Commands.literal("get")
                .then(
                    Commands.argument("key", StringArgumentType.string())
                        .suggests(AUTHORED_FACT_KEYS)
                        .executes(
                            context ->
                                executeGet(
                                    context.getSource(),
                                    StringArgumentType.getString(context, "key")))))
        .then(
            Commands.literal("remove")
                .then(
                    Commands.argument("key", StringArgumentType.string())
                        .suggests(AUTHORED_FACT_KEYS)
                        .executes(
                            context ->
                                executeRemove(
                                    context.getSource(),
                                    StringArgumentType.getString(context, "key")))))
        .then(
            Commands.literal("prune")
                .executes(
                    context ->
                        executePrune(
                            context.getSource(), context.getSource().getPlayerOrException()))
                .then(
                    Commands.argument("player", EntityArgument.player())
                        .executes(
                            context ->
                                executePrune(
                                    context.getSource(),
                                    EntityArgument.getPlayer(context, "player")))));
  }

  private static int executePrune(CommandSourceStack source, ServerPlayer player) {
    if (!ContentIssueTracker.errorsFor(ContentType.DIALOG).isEmpty()) {
      sendFailureMessage(
          source,
          "fact prune: dialogs have errors, their memory would be lost. Fix them first,"
              + " see /dqse validate.");
      return 0;
    }

    Optional<PlayerState> playerState = PlayerStateService.get(player.getUUID());
    if (playerState.isEmpty()) {
      sendFailureMessage(source, "fact prune: player state is not loaded.");
      return 0;
    }

    int prunedFacts = DialogMemory.pruneUnknown(playerState.get(), DialogContentRegistry.all());
    sendSuccessMessage(
        source,
        "fact prune: removed "
            + prunedFacts
            + " outdated dialog memory fact(s) of "
            + player.getName().getString()
            + ".");
    return 1;
  }

  private static int executeSet(CommandSourceStack source, String key, String rawValue)
      throws CommandSyntaxException {
    ServerPlayer player = source.getPlayerOrException();
    FactValue value = FactValue.parse(rawValue);
    PlayerStateService.setFact(player.getUUID(), FactScope.PLAYER, key, value);
    sendSuccessMessage(source, "fact set: " + key + " = " + formatFactValue(value));

    return 1;
  }

  private static int executeGet(CommandSourceStack source, String key)
      throws CommandSyntaxException {
    ServerPlayer player = source.getPlayerOrException();
    Optional<FactValue> fact = PlayerStateService.getFact(player.getUUID(), FactScope.PLAYER, key);
    if (fact.isPresent()) {
      sendInfoMessage(source, "fact get: " + key + " = " + formatFactValue(fact.get()));
    } else {
      sendFailureMessage(source, "fact get: key '" + key + "' not found.");
    }

    return 1;
  }

  private static int executeRemove(CommandSourceStack source, String key)
      throws CommandSyntaxException {
    ServerPlayer player = source.getPlayerOrException();
    if (PlayerStateService.removeFact(player.getUUID(), FactScope.PLAYER, key)) {
      sendSuccessMessage(source, "fact remove: " + key + " removed.");
    } else {
      sendFailureMessage(source, "fact remove: key '" + key + "' not found.");
    }

    return 1;
  }

  private static String formatFactValue(FactValue fact) {
    return fact.displayValue() + " [" + fact.type().name().toLowerCase(Locale.ROOT) + "]";
  }
}
