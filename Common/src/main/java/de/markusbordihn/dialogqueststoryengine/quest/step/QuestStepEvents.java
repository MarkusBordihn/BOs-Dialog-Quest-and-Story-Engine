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
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepEvent;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepTrigger;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.IndexedQuest;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestContentIndex;
import de.markusbordihn.dialogqueststoryengine.registry.QuestStepHandler;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class QuestStepEvents {

  private static final Map<UUID, ActiveQuestSteps> activeSteps = new HashMap<>();
  private static final Map<UUID, Player> pendingItemPickups = new LinkedHashMap<>();

  private QuestStepEvents() {}

  public static void handleEntityInteract(Player player, Entity target) {
    dispatch(
        player,
        Set.of(
            QuestStepTrigger.entityInteract(target.getUUID()),
            QuestStepTrigger.entityInteract(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType())),
            QuestStepTrigger.any(QuestStepEvent.ENTITY_INTERACT)),
        (handler, context) -> handler.onEntityInteract(context, target));
  }

  public static void handleItemPickup(Player player) {
    if (player != null && !player.level().isClientSide()) {
      pendingItemPickups.put(player.getUUID(), player);
    }
  }

  public static void flushItemPickups() {
    for (UUID playerUuid : List.copyOf(pendingItemPickups.keySet())) {
      flushItemPickups(playerUuid);
    }
  }

  public static void flushItemPickups(UUID playerUuid) {
    Player player = pendingItemPickups.remove(playerUuid);
    if (player == null) {
      return;
    }

    PlayerStateService.get(playerUuid)
        .ifPresent(
            playerState ->
                dispatchActiveQuests(
                    playerState,
                    player,
                    activeStepsOf(playerState).triggersOf(QuestStepEvent.ITEM_PICKUP),
                    QuestStepHandler::onItemPickup));
  }

  public static void handlePlayerBlockChange(Player player) {
    ResourceLocation dimension = player.level().dimension().location();
    dispatch(
        player,
        Set.of(
            QuestStepTrigger.blockChange(dimension, player.chunkPosition()),
            QuestStepTrigger.blockChange(dimension),
            QuestStepTrigger.any(QuestStepEvent.BLOCK_CHANGE)),
        QuestStepHandler::onPlayerBlockChange);
  }

  public static boolean hasLocationSteps() {
    return QuestContentIndex.current().hasBlockChangeSteps();
  }

  public static void handleEntityKilled(LivingEntity killed, DamageSource source) {
    if (killed.level().isClientSide() || !(source.getEntity() instanceof Player player)) {
      return;
    }

    dispatch(
        player,
        Set.of(
            QuestStepTrigger.entityKilled(BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType())),
            QuestStepTrigger.any(QuestStepEvent.ENTITY_KILLED)),
        (handler, context) -> handler.onEntityKilled(context, killed));
  }

  public static void forget(UUID playerUuid) {
    pendingItemPickups.remove(playerUuid);
    ActiveQuestSteps forgottenSteps = activeSteps.remove(playerUuid);
    if (forgottenSteps != null) {
      forgottenSteps.close();
    }
  }

  public static void clearAll() {
    List.copyOf(activeSteps.keySet()).forEach(QuestStepEvents::forget);
    pendingItemPickups.clear();
  }

  public static void handleQuestStarted(PlayerState playerState, ResourceLocation questId) {
    handleQuestStarted(playerState, resolvePlayer(playerState), questId);
  }

  public static void handleQuestStarted(
      PlayerState playerState, Player player, ResourceLocation questId) {
    dispatchLifecycle(
        playerState,
        player,
        questId,
        QuestStepHandler::onQuestStarted,
        (step, stepProgress) -> ActiveQuestSteps.isActive(stepProgress));
  }

  public static void handleQuestCompleted(PlayerState playerState, ResourceLocation questId) {
    handleQuestCompleted(playerState, resolvePlayer(playerState), questId);
  }

  public static void handleQuestCompleted(
      PlayerState playerState, Player player, ResourceLocation questId) {
    dispatchLifecycle(
        playerState,
        player,
        questId,
        QuestStepHandler::onQuestCompleted,
        (step, stepProgress) -> true);
  }

  public static void handleStepsActivated(
      PlayerState playerState, ResourceLocation questId, Collection<String> stepIds) {
    dispatchLifecycle(
        playerState,
        resolvePlayer(playerState),
        questId,
        QuestStepHandler::onQuestStarted,
        (step, stepProgress) ->
            stepIds.contains(step.id()) && ActiveQuestSteps.isActive(stepProgress));
  }

  private static void dispatch(
      Player player,
      Set<QuestStepTrigger> triggers,
      BiConsumer<QuestStepHandler, QuestStepContext> hook) {
    if (player == null || player.level().isClientSide()) {
      return;
    }

    PlayerStateService.get(player.getUUID())
        .ifPresent(playerState -> dispatchActiveQuests(playerState, player, triggers, hook));
  }

  static void dispatchActiveQuests(
      PlayerState playerState,
      Player player,
      Set<QuestStepTrigger> triggers,
      BiConsumer<QuestStepHandler, QuestStepContext> hook) {
    InventoryItemCounts itemCounts = new InventoryItemCounts(player);
    for (IndexedQuest quest : activeStepsOf(playerState).questsWaitingFor(triggers)) {
      QuestProgress questProgress = playerState.getQuest(quest.id());
      if (questProgress != null && questProgress.state() == QuestState.ACTIVE) {
        dispatchActiveSteps(
            playerState, player, quest, questProgress, triggers, itemCounts, hook);
      }
    }
  }

  private static void dispatchActiveSteps(
      PlayerState playerState,
      Player player,
      IndexedQuest quest,
      QuestProgress questProgress,
      Set<QuestStepTrigger> triggers,
      InventoryItemCounts itemCounts,
      BiConsumer<QuestStepHandler, QuestStepContext> hook) {
    for (IndexedQuest.Step step : quest.eventSteps()) {
      RawQuestStep definition = step.definition();
      StepProgress stepProgress = questProgress.steps().get(definition.id());
      if (!ActiveQuestSteps.isActive(stepProgress)
          || Collections.disjoint(step.triggers(), triggers)) {
        continue;
      }

      hook.accept(
          step.handler(),
          new QuestStepContext(
              player, playerState, quest.id(), definition, stepProgress, itemCounts));
      if (!stepProgress.equals(questProgress.steps().get(definition.id()))) {
        // Completion actions and listeners may give or take items.
        itemCounts.reset();
      }
    }
  }

  private static ActiveQuestSteps activeStepsOf(PlayerState playerState) {
    ActiveQuestSteps currentSteps = activeSteps.get(playerState.playerUuid());
    if (currentSteps != null && !currentSteps.isOutdated(playerState)) {
      return currentSteps;
    }

    if (currentSteps != null) {
      currentSteps.close();
    }
    ActiveQuestSteps rebuiltSteps = new ActiveQuestSteps(playerState);
    activeSteps.put(playerState.playerUuid(), rebuiltSteps);
    return rebuiltSteps;
  }

  private static void dispatchLifecycle(
      PlayerState playerState,
      Player player,
      ResourceLocation questId,
      BiConsumer<QuestStepHandler, QuestStepContext> hook,
      BiPredicate<RawQuestStep, StepProgress> stepFilter) {
    QuestProgress questProgress = playerState.getQuest(questId);
    QuestDefinition definition = QuestContentRegistry.get(questId).orElse(null);
    if (questProgress == null || definition == null) {
      return;
    }

    InventoryItemCounts itemCounts = new InventoryItemCounts(player);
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
                          player, playerState, questId, step, stepProgress, itemCounts)));
    }
  }

  private static Player resolvePlayer(PlayerState playerState) {
    MinecraftServer server = ServerEvents.getServer();
    return server != null ? server.getPlayerList().getPlayer(playerState.playerUuid()) : null;
  }
}
