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

package de.markusbordihn.dialogqueststoryengine.item;

import de.markusbordihn.dialogqueststoryengine.client.screen.ScreenType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.InteractionListMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.OpenOverviewScreenMessage;
import de.markusbordihn.dialogqueststoryengine.server.EditorContentSync;
import de.markusbordihn.dialogqueststoryengine.utils.BlockUUID;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class InteractionWandItem extends Item {

  public InteractionWandItem() {
    super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
  }

  public static InteractionResult openBlockEditor(
      ServerPlayer player, Level level, BlockPos blockPos) {
    TargetKind kind =
        level.getBlockEntity(blockPos) != null ? TargetKind.BLOCK_ENTITY : TargetKind.BLOCK;
    return openEditor(
        player, BlockUUID.fromBlockPos(level.dimension(), blockPos), kind, level, blockPos);
  }

  public static InteractionResult openEntityEditor(ServerPlayer player, Entity target) {
    return openEditor(player, target.getUUID(), TargetKind.ENTITY, target.level(), null);
  }

  private static InteractionResult openEditor(
      ServerPlayer player, UUID targetId, TargetKind kind, Level level, BlockPos blockPos) {
    if (!canUseEditor(player)) {
      return InteractionResult.FAIL;
    }

    List<InteractionEntry> existing =
        InteractionSavedData.get(player.server).getInteractionsForTarget(targetId);
    EditorContentSync.send(player);
    NetworkHandlerManager.sendToPlayer(
        player,
        new InteractionListMessage(
            existing, targetId, kind, level.dimension().location(), blockPos));
    return InteractionResult.SUCCESS;
  }

  private static boolean canUseEditor(ServerPlayer player) {
    if (player.hasPermissions(2)) {
      return true;
    }

    player.sendSystemMessage(
        Component.literal("Insufficient permissions.").withStyle(ChatFormatting.RED));
    return false;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(
      Level level, Player player, InteractionHand hand) {
    ItemStack itemStack = player.getItemInHand(hand);
    if (hand != InteractionHand.MAIN_HAND) {
      return InteractionResultHolder.pass(itemStack);
    }

    if (player instanceof ServerPlayer serverPlayer) {
      if (!canUseEditor(serverPlayer)) {
        return InteractionResultHolder.fail(itemStack);
      }

      EditorContentSync.send(serverPlayer);
      NetworkHandlerManager.sendToPlayer(
          serverPlayer, new OpenOverviewScreenMessage(ScreenType.MAIN));
    }
    return InteractionResultHolder.success(itemStack);
  }

  @Override
  public InteractionResult useOn(UseOnContext context) {
    if (context.getPlayer() == null) {
      return InteractionResult.PASS;
    }

    return context.getPlayer() instanceof ServerPlayer serverPlayer
        ? openBlockEditor(serverPlayer, context.getLevel(), context.getClickedPos())
        : InteractionResult.SUCCESS;
  }

  @Override
  public InteractionResult interactLivingEntity(
      ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
    return player instanceof ServerPlayer serverPlayer
        ? openEntityEditor(serverPlayer, target)
        : InteractionResult.SUCCESS;
  }

  @Override
  public void appendHoverText(
      ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
    tooltip.add(
        Component.translatable(this.getDescriptionId() + ".tooltip.target")
            .withStyle(ChatFormatting.GRAY));
    tooltip.add(
        Component.translatable(this.getDescriptionId() + ".tooltip.air")
            .withStyle(ChatFormatting.GRAY));
  }

  @Override
  public boolean isFoil(ItemStack stack) {
    return true;
  }
}
