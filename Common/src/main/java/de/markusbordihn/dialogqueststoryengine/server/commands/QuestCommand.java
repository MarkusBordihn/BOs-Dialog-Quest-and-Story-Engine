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
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.api.quest.QuestManager;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestRewardClaimReason;
import de.markusbordihn.dialogqueststoryengine.data.quest.RewardClaimState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.server.commands.suggestion.ContentIdSuggestions;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class QuestCommand extends Command {

  private static final String CLAIM_MESSAGE_PREFIX =
      "message." + Constants.MOD_ID + ".reward_claim.";
  private static final SuggestionProvider<CommandSourceStack> CLAIMABLE_QUESTS =
      (context, builder) -> {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
          return builder.buildFuture();
        }

        return SharedSuggestionProvider.suggestResource(
            PlayerStateService.get(player.getUUID()).stream()
                .flatMap(playerState -> playerState.allQuests().entrySet().stream())
                .filter(
                    quest -> quest.getValue().rewardClaimState() == RewardClaimState.AVAILABLE)
                .map(Map.Entry::getKey),
            builder);
      };

  private QuestCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("quest")
        .then(
            Commands.literal("claim")
                .then(
                    Commands.argument("id", ResourceLocationArgument.id())
                        .suggests(CLAIMABLE_QUESTS)
                        .executes(
                            context ->
                                executeClaim(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, "id")))))
        .then(
            Commands.literal("start")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                .then(
                    Commands.argument("id", ResourceLocationArgument.id())
                        .suggests(ContentIdSuggestions.QUESTS)
                        .executes(
                            context ->
                                executeStart(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, "id"),
                                    context.getSource().getPlayerOrException()))
                        .then(
                            Commands.argument("target", EntityArgument.player())
                                .executes(
                                    context ->
                                        executeStart(
                                            context.getSource(),
                                            ResourceLocationArgument.getId(context, "id"),
                                            EntityArgument.getPlayer(context, "target"))))))
        .then(
            Commands.literal("complete")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                .then(
                    Commands.argument("id", ResourceLocationArgument.id())
                        .suggests(ContentIdSuggestions.QUESTS)
                        .executes(
                            context ->
                                executeComplete(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, "id"),
                                    context.getSource().getPlayerOrException()))
                        .then(
                            Commands.argument("target", EntityArgument.player())
                                .executes(
                                    context ->
                                        executeComplete(
                                            context.getSource(),
                                            ResourceLocationArgument.getId(context, "id"),
                                            EntityArgument.getPlayer(context, "target"))))))
        .then(
            Commands.literal("reset")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                .then(
                    Commands.argument("id", ResourceLocationArgument.id())
                        .suggests(ContentIdSuggestions.QUESTS)
                        .executes(
                            context ->
                                executeReset(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, "id"),
                                    context.getSource().getPlayerOrException()))
                        .then(
                            Commands.argument("target", EntityArgument.player())
                                .executes(
                                    context ->
                                        executeReset(
                                            context.getSource(),
                                            ResourceLocationArgument.getId(context, "id"),
                                            EntityArgument.getPlayer(context, "target"))))))
        .then(
            Commands.literal("state")
                .requires(source -> source.hasPermission(PERMISSION_LEVEL))
                .then(
                    Commands.argument("id", ResourceLocationArgument.id())
                        .suggests(ContentIdSuggestions.QUESTS)
                        .executes(
                            context ->
                                executeState(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, "id"),
                                    context.getSource().getPlayerOrException()))
                        .then(
                            Commands.argument("target", EntityArgument.player())
                                .executes(
                                    context ->
                                        executeState(
                                            context.getSource(),
                                            ResourceLocationArgument.getId(context, "id"),
                                            EntityArgument.getPlayer(context, "target"))))));
  }

  private static int executeClaim(CommandSourceStack source, ResourceLocation questId)
      throws CommandSyntaxException {
    Component questTitle =
        QuestContentRegistry.get(questId)
            .map(definition -> Component.translatable(definition.display().titleKey()))
            .orElseGet(() -> Component.literal(questId.toString()));
    Optional<QuestRewardClaimReason> rejection =
        QuestManager.claimRewards(source.getPlayerOrException(), questId);
    if (rejection.isPresent()) {
      sendFailureMessage(
          source,
          Component.translatable(
              CLAIM_MESSAGE_PREFIX
                  + "rejected."
                  + rejection.get().name().toLowerCase(Locale.ROOT),
              questTitle));
      return 0;
    }

    sendSuccessMessage(
        source, Component.translatable(CLAIM_MESSAGE_PREFIX + "success", questTitle));
    return 1;
  }

  private static int executeStart(
      CommandSourceStack source, ResourceLocation questId, ServerPlayer target) {
    return QuestManager.start(target, questId)
        .map(
            result -> {
              sendSuccessMessage(
                  source,
                  "quest start: "
                      + questId
                      + " for "
                      + target.getGameProfile().getName()
                      + " -> "
                      + result.questProgress().state());
              return 1;
            })
        .orElseGet(
            () -> {
              sendFailureMessage(
                  source,
                  PlayerStateService.isLoaded(target.getUUID())
                      ? "quest start: quest definition is not loaded."
                      : "quest start: player state not loaded.");
              return 0;
            });
  }

  private static int executeComplete(
      CommandSourceStack source, ResourceLocation questId, ServerPlayer target) {
    return QuestManager.complete(target, questId)
        .map(
            result -> {
              sendSuccessMessage(
                  source,
                  "quest complete: "
                      + questId
                      + " for "
                      + target.getGameProfile().getName()
                      + " -> "
                      + result.questProgress().state());
              return 1;
            })
        .orElseGet(
            () -> {
              sendFailureMessage(source, "quest complete: quest not found in player state.");
              return 0;
            });
  }

  private static int executeReset(
      CommandSourceStack source, ResourceLocation questId, ServerPlayer target) {
    if (QuestManager.reset(target, questId).isEmpty()) {
      sendFailureMessage(source, "quest reset: quest not found in player state.");
      return 0;
    }

    sendSuccessMessage(
        source, "quest reset: " + questId + " for " + target.getGameProfile().getName());
    return 1;
  }

  private static int executeState(
      CommandSourceStack source, ResourceLocation questId, ServerPlayer target) {
    return PlayerStateService.get(target.getUUID())
        .map(playerState -> playerState.getQuest(questId))
        .map(
            questProgress -> {
              sendInfoMessage(
                  source,
                  "quest state: "
                      + questId
                      + " for "
                      + target.getGameProfile().getName()
                      + " -> "
                      + formatQuestProgress(questProgress));
              return 1;
            })
        .orElseGet(
            () -> {
              sendInfoMessage(
                  source,
                  "quest state: "
                      + questId
                      + " for "
                      + target.getGameProfile().getName()
                      + " -> NOT_STARTED");
              return 1;
            });
  }

  private static String formatQuestProgress(QuestProgress questProgress) {
    StringBuilder builder =
        new StringBuilder(questProgress.state().name())
            .append(" rev=")
            .append(questProgress.revision());
    for (Map.Entry<String, StepProgress> entry : questProgress.steps().entrySet()) {
      StepProgress stepProgress = entry.getValue();
      builder
          .append(" | ")
          .append(entry.getKey())
          .append("=")
          .append(stepProgress.state())
          .append(" ")
          .append(stepProgress.progress())
          .append("/")
          .append(stepProgress.required());
    }
    return builder.toString();
  }
}
