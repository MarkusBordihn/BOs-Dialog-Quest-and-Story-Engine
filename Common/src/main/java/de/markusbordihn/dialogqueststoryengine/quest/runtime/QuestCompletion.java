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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.RewardClaimState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardClaimMode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.quest.reward.RewardGrantService;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepEvents;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class QuestCompletion {

  private QuestCompletion() {}

  static boolean evaluateCompletion(
      PlayerState playerState,
      ActionContext actionContext,
      ResourceLocation questId,
      QuestProgress questProgress,
      Map<String, StepProgress> changedSteps) {
    if (questProgress.state() != QuestState.ACTIVE) {
      return false;
    }

    Optional<QuestDefinition> definition = QuestContentRegistry.get(questId);
    CompletionPolicy policy =
        definition
            .map(questDefinition -> questDefinition.logic().completionPolicy())
            .orElse(CompletionPolicy.ALL_STEPS);

    Collection<StepProgress> steps = questProgress.steps().values();
    boolean complete =
        switch (policy) {
          case ANY_STEP -> steps.stream().anyMatch(StepProgress::complete);
          case ALL_STEPS -> {
            List<StepProgress> nonHidden =
                steps.stream().filter(step -> step.state() != StepState.HIDDEN).toList();
            yield !nonHidden.isEmpty() && nonHidden.stream().allMatch(StepProgress::done);
          }
        };

    if (!complete) {
      return false;
    }

    if (policy == CompletionPolicy.ANY_STEP) {
      skipRemainingSteps(questProgress, changedSteps);
    }

    finalizeCompletion(playerState, actionContext, definition, questId, questProgress);
    return true;
  }

  static void finalizeCompletion(
      PlayerState playerState,
      ActionContext actionContext,
      Optional<QuestDefinition> definition,
      ResourceLocation questId,
      QuestProgress questProgress) {
    questProgress.setState(QuestState.COMPLETED);
    playerState.markDirty();
    PlayerStateEvents.fireQuestCompleted(playerState.playerUuid(), questId, questProgress);
    QuestStepEvents.handleQuestCompleted(playerState, questId);
    applyCompletionActionsOnce(playerState, actionContext, definition, questProgress);
    definition.ifPresent(
        quest -> applyCompletionRewards(playerState, actionContext, quest, questProgress));
    boolean resetByCompletionAction = playerState.getQuest(questId) != questProgress;
    if (!resetByCompletionAction) {
      QuestTrackingService.clearIfTracked(
          resolvePlayer(playerState, actionContext), playerState, questId);
    }
  }

  private static void applyCompletionRewards(
      PlayerState playerState,
      ActionContext actionContext,
      QuestDefinition definition,
      QuestProgress questProgress) {
    RewardSection rewards = definition.rewards();
    if (rewards.isEmpty() || questProgress.rewardClaimState() != RewardClaimState.NONE) {
      return;
    }

    if (rewards.claimMode() == RewardClaimMode.MANUAL) {
      questProgress.setRewardClaimState(RewardClaimState.AVAILABLE);
      return;
    }

    ServerPlayer player = resolvePlayer(playerState, actionContext);
    if (player == null) {
      questProgress.setRewardClaimState(RewardClaimState.AVAILABLE);
      return;
    }

    boolean rejected =
        RewardGrantService.grantAll(
                player,
                rewards.entries(),
                () -> questProgress.setRewardClaimState(RewardClaimState.CLAIMED))
            .isPresent();
    if (rejected) {
      questProgress.setRewardClaimState(RewardClaimState.AVAILABLE);
    }
  }

  private static void skipRemainingSteps(
      QuestProgress questProgress, Map<String, StepProgress> changedSteps) {
    for (String stepId : List.copyOf(questProgress.steps().keySet())) {
      StepProgress progress = questProgress.steps().get(stepId);
      if (progress.state() == StepState.ACTIVE || progress.state() == StepState.LOCKED) {
        StepProgress skipped = progress.skipped();
        questProgress.putStep(stepId, skipped);
        changedSteps.put(stepId, skipped);
      }
    }
  }

  static boolean applyCompletionActionsOnce(
      PlayerState playerState,
      ActionContext actionContext,
      Optional<QuestDefinition> definition,
      QuestProgress questProgress) {
    if (questProgress.completionActionsApplied() || definition.isEmpty()) {
      return false;
    }

    ActionList completionActions = definition.get().onComplete();
    ActionContext completionContext = completionContext(playerState, actionContext);
    if (completionContext == null && !completionActions.isEmpty()) {
      return false;
    }

    questProgress.setCompletionActionsApplied(true);
    playerState.markDirty();
    completionActions.execute(completionContext);
    return !completionActions.isEmpty();
  }

  private static ActionContext completionContext(
      PlayerState playerState, ActionContext actionContext) {
    if (actionContext != null) {
      return actionContext;
    }

    ServerPlayer player = resolvePlayer(playerState, null);
    return player == null
        ? null
        : new ActionContext(
            player, playerState, player.server, "quest-complete", Optional.empty());
  }

  static ServerPlayer resolvePlayer(PlayerState playerState, ActionContext actionContext) {
    if (actionContext != null && actionContext.player() != null) {
      return actionContext.player();
    }
    MinecraftServer server = ServerEvents.getServer();
    return server == null ? null : server.getPlayerList().getPlayer(playerState.playerUuid());
  }
}
