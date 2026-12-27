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

package de.markusbordihn.dialogqueststoryengine.interaction.binding;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.block.HolopadBlock;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.interaction.binding.BindManager.BindContext;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class InteractionBinder {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private InteractionBinder() {}

  public static void handleBind(
      ServerPlayer player,
      UUID targetId,
      TargetKind targetKind,
      BlockPos blockPos,
      ResourceLocation dimension) {
    BindContext bindContext = BindManager.consumeBind(player);
    InteractionSavedData data = InteractionSavedData.get(player.server);

    if (bindContext.unbind()) {
      InteractionEventType eventType =
          bindContext.type() != null
              ? InteractionEntry.resolveEventType(targetKind, bindContext.type())
              : null;
      if (eventType != null) {
        player.sendSystemMessage(
            data.unregister(targetId, eventType)
                ? Component.literal(
                        "\u2716 Removed "
                            + eventType.resourceLocation().getPath()
                            + " trigger from "
                            + targetKind
                            + locationString(blockPos)
                            + ".")
                    .withStyle(ChatFormatting.YELLOW)
                : Component.literal(
                        "No "
                            + eventType.resourceLocation().getPath()
                            + " trigger found on "
                            + targetKind
                            + locationString(blockPos)
                            + ".")
                    .withStyle(ChatFormatting.RED));
      } else {
        int count = data.unregisterAll(targetId);
        player.sendSystemMessage(
            count > 0
                ? Component.literal(
                        "\u2716 Removed "
                            + count
                            + " trigger(s) from "
                            + targetKind
                            + locationString(blockPos)
                            + ".")
                    .withStyle(ChatFormatting.YELLOW)
                : Component.literal(
                        "No INTERACTIONS found on " + targetKind + locationString(blockPos) + ".")
                    .withStyle(ChatFormatting.RED));
      }
    } else {
      InteractionEntry entry =
          targetKind == TargetKind.ENTITY
              ? InteractionEntry.forEntityInteract(
                  targetId, bindContext.type(), bindContext.label(), dimension)
              : InteractionEntry.forBlockInteract(
                  targetId,
                  blockPos,
                  targetKind,
                  bindContext.type(),
                  bindContext.label(),
                  dimension);
      if (!isApplicable(player, bindContext.type(), targetKind, blockPos)) {
        player.sendSystemMessage(
            Component.literal(
                    "\u2716 The type "
                        + bindContext.type().key()
                        + " does not work on "
                        + targetKind
                        + locationString(blockPos)
                        + ".")
                .withStyle(ChatFormatting.RED));
        return;
      }

      if (data.registerUnlessOccupied(Optional.empty(), entry).isEmpty()) {
        player.sendSystemMessage(
            Component.literal(
                    "\u2716 "
                        + targetKind
                        + locationString(blockPos)
                        + " already has the "
                        + entry.eventType().resourceLocation().getPath()
                        + " trigger '"
                        + data.getInteraction(targetId, entry.eventType()).label()
                        + "'. Remove it first with /dqse unbind "
                        + bindContext.type().key()
                        + ".")
                .withStyle(ChatFormatting.RED));
        return;
      }

      player.sendSystemMessage(
          Component.literal(
                  "\u2714 Registered "
                      + entry.eventType().resourceLocation().getPath()
                      + " trigger '"
                      + bindContext.label()
                      + "' on "
                      + targetKind
                      + locationString(blockPos)
                      + ".")
              .withStyle(ChatFormatting.GREEN));
      log.info("Player {} registered trigger: {}", player.getName().getString(), entry);
    }
  }

  private static boolean isApplicable(
      ServerPlayer player, InteractionType type, TargetKind targetKind, BlockPos blockPos) {
    boolean isHolopad =
        blockPos != null
            && player.level().getBlockState(blockPos).getBlock() instanceof HolopadBlock;
    return type.isApplicableTo(targetKind, isHolopad);
  }

  private static String locationString(BlockPos blockPos) {
    return blockPos != null ? " at " + blockPos.toShortString() : "";
  }
}
