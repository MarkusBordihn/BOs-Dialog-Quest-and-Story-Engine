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

package de.markusbordihn.dialogqueststoryengine.interaction;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.interaction.binding.BindManager;
import de.markusbordihn.dialogqueststoryengine.interaction.binding.InteractionBinder;
import de.markusbordihn.dialogqueststoryengine.interaction.trigger.AreaTriggerTracker;
import de.markusbordihn.dialogqueststoryengine.interaction.trigger.ContentTriggerIndex;
import de.markusbordihn.dialogqueststoryengine.item.InteractionWandItem;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepEvents;
import de.markusbordihn.dialogqueststoryengine.utils.BlockUUID;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class InteractionEvents {

  private static final Map<UUID, PlayerBlockLocation> lastPlayerBlockLocations = new HashMap<>();

  private InteractionEvents() {}

  public static void handlePlayerTick(Player player) {
    if (player.level().isClientSide()) {
      return;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    boolean stepOnActive = InteractionManager.hasStepOnInteractions(serverPlayer.server);
    boolean areaActive = ContentTriggerIndex.hasAreaTriggers();
    boolean locationStepsActive = QuestStepEvents.hasLocationSteps();
    if (!stepOnActive && !areaActive && !locationStepsActive) {
      return;
    }

    PlayerBlockLocation currentLocation =
        new PlayerBlockLocation(player.level().dimension().location(), player.blockPosition());
    PlayerBlockLocation previousLocation = lastPlayerBlockLocations.get(player.getUUID());
    if (currentLocation.equals(previousLocation)) {
      return;
    }

    lastPlayerBlockLocations.put(player.getUUID(), currentLocation);
    if (previousLocation == null) {
      AreaTriggerTracker.rememberStartPosition(
          player.getUUID(), currentLocation.dimension(), currentLocation.blockPos());
      return;
    }

    if (stepOnActive) {
      handleStepOnBlock(player, currentLocation.blockPos().below(), player.level());
    }
    if (areaActive) {
      AreaTriggerTracker.handleBlockChange(
          serverPlayer, currentLocation.dimension(), currentLocation.blockPos());
    }
    if (locationStepsActive) {
      QuestStepEvents.handlePlayerBlockChange(serverPlayer);
    }
  }

  public static void handlePlayerJoin(Player player) {
    if (player.level().isClientSide()) {
      return;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    for (InteractionDefinition definition : ContentTriggerIndex.joinTriggers()) {
      InteractionDefinitionExecutor.execute(definition, serverPlayer, serverPlayer.server);
    }
  }

  public static void handleItemUse(Player player, ItemStack itemStack) {
    if (player.level().isClientSide() || itemStack.getItem() instanceof InteractionWandItem) {
      return;
    }

    ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
    List<InteractionDefinition> definitions = ContentTriggerIndex.itemTriggersFor(itemId);
    if (definitions.isEmpty()) {
      return;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    for (InteractionDefinition definition : definitions) {
      InteractionDefinitionExecutor.execute(definition, serverPlayer, serverPlayer.server);
    }
  }

  public static void handlePlayerLeave(Player player) {
    lastPlayerBlockLocations.remove(player.getUUID());
    AreaTriggerTracker.forget(player.getUUID());
  }

  public static void clearTrackingData() {
    lastPlayerBlockLocations.clear();
    AreaTriggerTracker.clearAll();
  }

  public static boolean handleRightClickEntity(Player player, Entity target) {
    if (player.level().isClientSide()) {
      return false;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    if (player.getMainHandItem().getItem() instanceof InteractionWandItem) {
      if (!(target instanceof LivingEntity)) {
        return false;
      }

      InteractionWandItem.openEntityEditor(serverPlayer, target);
      return true;
    }

    QuestStepEvents.handleEntityInteract(player, target);

    UUID targetId = target.getUUID();

    if (BindManager.isBinding(player)) {
      InteractionBinder.handleBind(
          serverPlayer, targetId, TargetKind.ENTITY, null, target.level().dimension().location());
      return false;
    }
    return InteractionDispatcher.dispatchFor(
        serverPlayer.server, targetId, InteractionEventType.ON_ENTITY_INTERACT, serverPlayer);
  }

  public static boolean handleRightClickBlock(Player player, BlockPos blockPos, Level level) {
    if (level.isClientSide()) {
      return false;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    if (player.getMainHandItem().getItem() instanceof InteractionWandItem) {
      InteractionWandItem.openBlockEditor(serverPlayer, level, blockPos);
      return true;
    }

    UUID targetId = BlockUUID.fromBlockPos(level.dimension(), blockPos);

    if (BindManager.isBinding(player)) {
      TargetKind kind =
          level.getBlockEntity(blockPos) != null ? TargetKind.BLOCK_ENTITY : TargetKind.BLOCK;
      InteractionBinder.handleBind(
          serverPlayer, targetId, kind, blockPos, level.dimension().location());
      return false;
    }

    return InteractionDispatcher.dispatchFor(
        serverPlayer.server, targetId, InteractionEventType.ON_BLOCK_INTERACT, serverPlayer);
  }

  public static void handleStepOnBlock(Entity entity, BlockPos blockPos, Level level) {
    if (level.isClientSide() || !(entity instanceof Player player)) {
      return;
    }

    ServerPlayer serverPlayer = (ServerPlayer) player;
    InteractionDispatcher.dispatchFor(
        serverPlayer.server,
        BlockUUID.fromBlockPos(level.dimension(), blockPos),
        InteractionEventType.ON_STEP_ON,
        serverPlayer);
  }

  private record PlayerBlockLocation(ResourceLocation dimension, BlockPos blockPos) {}
}
