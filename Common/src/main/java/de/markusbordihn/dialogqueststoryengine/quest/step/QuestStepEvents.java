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

package de.markusbordihn.dialogqueststoryengine.quest.step;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.LocationStepType;
import de.markusbordihn.dialogqueststoryengine.registry.QuestStepHandler;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class QuestStepEvents {

  private static volatile boolean locationStepsPresent;

  private QuestStepEvents() {}

  public static void handleEntityInteract(Player player, Entity target) {
    dispatch(player, (handler, context) -> handler.onEntityInteract(context, target));
  }

  public static void handleItemPickup(Player player) {
    dispatch(player, QuestStepHandler::onItemPickup);
  }

  public static void handlePlayerBlockChange(Player player) {
    dispatch(player, QuestStepHandler::onPlayerBlockChange);
  }

  public static boolean hasLocationSteps() {
    return locationStepsPresent;
  }

  public static void updateLocationStepsPresent(Collection<QuestDefinition> questDefinitions) {
    locationStepsPresent =
        questDefinitions.stream()
            .flatMap(definition -> definition.logic().steps().values().stream())
            .anyMatch(step -> LocationStepType.TYPE_ID.equals(step.type()));
  }

  public static void handleEntityKilled(LivingEntity killed, DamageSource source) {
    if (killed.level().isClientSide() || !(source.getEntity() instanceof Player player)) {
      return;
    }
    dispatch(player, (handler, context) -> handler.onEntityKilled(context, killed));
  }

  public static void handleQuestStarted(PlayerState playerState, ResourceLocation questId) {
    handleQuestStarted(playerState, resolvePlayer(playerState), questId);
  }

  public static void handleQuestStarted(
      PlayerState playerState, Player player, ResourceLocation questId) {
    dispatchLifecycle(playerState, player, questId, QuestStepHandler::onQuestStarted, true);
  }

  public static void handleQuestCompleted(PlayerState playerState, ResourceLocation questId) {
    handleQuestCompleted(playerState, resolvePlayer(playerState), questId);
  }

  public static void handleQuestCompleted(
      PlayerState playerState, Player player, ResourceLocation questId) {
    dispatchLifecycle(playerState, player, questId, QuestStepHandler::onQuestCompleted, false);
  }

  public static void handleStepsActivated(
      PlayerState playerState, ResourceLocation questId, Collection<String> stepIds) {
    Player player = resolvePlayer(playerState);
    QuestProgress questProgress = playerState.getQuest(questId);
    if (questProgress == null) {
      return;
    }

    QuestContentRegistry.get(questId)
        .ifPresent(
            definition ->
                dispatchSteps(
                    player,
                    playerState,
                    definition,
                    questProgress,
                    QuestStepHandler::onQuestStarted,
                    (step, stepProgress) ->
                        stepIds.contains(step.id()) && isActive(stepProgress)));
  }

  private static void dispatch(Player player, BiConsumer<QuestStepHandler, QuestStepContext> hook) {
    if (player == null || player.level().isClientSide()) {
      return;
    }

    PlayerStateService.get(player.getUUID())
        .ifPresent(playerState -> dispatchActiveQuests(playerState, player, hook));
  }

  static void dispatchActiveQuests(
      PlayerState playerState,
      Player player,
      BiConsumer<QuestStepHandler, QuestStepContext> hook) {
    List<ResourceLocation> questIdsBeforeDispatch =
        List.copyOf(playerState.allQuests().keySet());
    for (ResourceLocation questId : questIdsBeforeDispatch) {
      if (playerState.getQuest(questId).state() == QuestState.ACTIVE) {
        dispatchLifecycle(playerState, player, questId, hook, true);
      }
    }
  }

  private static boolean isActive(StepProgress stepProgress) {
    return stepProgress.state() == StepState.ACTIVE;
  }

  private static void dispatchLifecycle(
      PlayerState playerState,
      Player player,
      ResourceLocation questId,
      BiConsumer<QuestStepHandler, QuestStepContext> hook,
      boolean activeStepsOnly) {
    QuestProgress questProgress = playerState.getQuest(questId);
    if (questProgress == null) {
      return;
    }

    QuestContentRegistry.get(questId)
        .ifPresent(
            definition ->
                dispatchSteps(
                    player,
                    playerState,
                    definition,
                    questProgress,
                    hook,
                    (step, stepProgress) -> !activeStepsOnly || isActive(stepProgress)));
  }

  private static void dispatchSteps(
      Player player,
      PlayerState playerState,
      QuestDefinition definition,
      QuestProgress questProgress,
      BiConsumer<QuestStepHandler, QuestStepContext> hook,
      BiPredicate<RawQuestStep, StepProgress> stepFilter) {
    for (RawQuestStep step : definition.logic().steps().values()) {
      StepProgress stepProgress = questProgress.steps().get(step.id());
      if (stepProgress == null || !stepFilter.test(step, stepProgress)) {
        continue;
      }

      Registries.QUEST_STEPS
          .get(step.type())
          .filter(QuestStepHandler::supported)
          .ifPresent(
              handler ->
                  hook.accept(
                      handler,
                      new QuestStepContext(
                          player, playerState, definition.id(), step, stepProgress)));
    }
  }

  private static Player resolvePlayer(PlayerState playerState) {
    MinecraftServer server = ServerEvents.getServer();
    return server != null ? server.getPlayerList().getPlayer(playerState.playerUuid()) : null;
  }
}
