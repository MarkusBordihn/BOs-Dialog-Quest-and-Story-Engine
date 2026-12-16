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

package de.markusbordihn.dialogqueststoryengine.state;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDeltaPacket;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestChangeResult;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class QuestProgressSync {

  private QuestProgressSync() {}

  public static void register() {
    PlayerStateEvents.addQuestChangedListener(QuestProgressSync::onQuestChanged);
    PlayerStateEvents.addFactChangedListener(
        (playerUuid, scope, key, value) -> QuestCatalogSync.markDirty(playerUuid));
    PlayerStateEvents.addStoryUnlockedListener(
        (playerUuid, storyId) -> QuestCatalogSync.markDirty(playerUuid));
    PlayerStateEvents.addStoryReadListener(
        (playerUuid, storyId) -> QuestCatalogSync.markDirty(playerUuid));
  }

  private static void onQuestChanged(UUID playerUuid, QuestChangeResult change) {
    ServerPlayer player = resolveOnlinePlayer(playerUuid);
    if (player == null) {
      return;
    }
    PlayerState playerState = PlayerStateService.get(playerUuid).orElse(null);
    if (playerState == null) {
      return;
    }

    QuestCatalogSync.sendQuest(player, playerState, change.questId());

    QuestProgress progress = change.questProgress();
    NetworkHandlerManager.sendToPlayer(
        player,
        new QuestDeltaPacket(
            change.questId(),
            progress.state(),
            change.changedSteps(),
            progress.rewardClaimState(),
            progress.revision()));

    for (ResourceLocation dependent : QuestContentRegistry.dependentsOf(change.questId())) {
      QuestCatalogSync.sendQuest(player, playerState, dependent);
    }
    QuestCatalogSync.markDirty(playerUuid);
  }

  private static ServerPlayer resolveOnlinePlayer(UUID playerUuid) {
    MinecraftServer server = ServerEvents.getServer();
    return server == null ? null : server.getPlayerList().getPlayer(playerUuid);
  }
}
