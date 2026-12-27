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

import com.google.common.collect.Lists;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogRemovePacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogResetPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogUpsertPacket;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestCatalogView;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class QuestCatalogSync {

  private static final Map<UUID, QuestCatalogView> sentCatalogs = new HashMap<>();

  private QuestCatalogSync() {}

  public static void sendInitial(ServerPlayer player, PlayerState playerState) {
    forget(player.getUUID());
    List<List<QuestDisplayCatalogEntry>> pages =
        Lists.partition(
            catalogOf(player).applyStateChanges(player, playerState).changed(),
            QuestDisplayCatalogResetPacket.MAXIMUM_ENTRIES);
    NetworkHandlerManager.sendToPlayer(
        player, new QuestDisplayCatalogResetPacket(pages.isEmpty() ? List.of() : pages.get(0)));
    for (int i = 1; i < pages.size(); i++) {
      NetworkHandlerManager.sendToPlayer(
          player, new QuestDisplayCatalogUpsertPacket(pages.get(i)));
    }
  }

  public static void sendStateChanges(ServerPlayer player, PlayerState playerState) {
    send(player, catalogOf(player).applyStateChanges(player, playerState));
  }

  public static void sendChanges(ServerPlayer player) {
    PlayerStateService.get(player.getUUID())
        .ifPresent(
            playerState ->
                send(player, catalogOf(player).applyStateAndWorldChanges(player, playerState)));
  }

  public static void forget(UUID playerUuid) {
    QuestCatalogView forgottenCatalog = sentCatalogs.remove(playerUuid);
    if (forgottenCatalog != null) {
      forgottenCatalog.close();
    }
  }

  public static void clearAll() {
    sentCatalogs.values().forEach(QuestCatalogView::close);
    sentCatalogs.clear();
  }

  private static QuestCatalogView catalogOf(ServerPlayer player) {
    return sentCatalogs.computeIfAbsent(player.getUUID(), playerUuid -> new QuestCatalogView());
  }

  private static void send(
      ServerPlayer player, SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> delta) {
    for (List<ResourceLocation> page :
        Lists.partition(delta.removed(), QuestDisplayCatalogRemovePacket.MAXIMUM_ENTRIES)) {
      NetworkHandlerManager.sendToPlayer(player, new QuestDisplayCatalogRemovePacket(page));
    }
    for (List<QuestDisplayCatalogEntry> page :
        Lists.partition(delta.changed(), QuestDisplayCatalogResetPacket.MAXIMUM_ENTRIES)) {
      NetworkHandlerManager.sendToPlayer(player, new QuestDisplayCatalogUpsertPacket(page));
    }
  }
}
