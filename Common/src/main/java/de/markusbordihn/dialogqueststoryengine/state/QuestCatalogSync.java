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
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogRemovePacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogResetPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDisplayCatalogUpsertPacket;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestDisplayCatalogService;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class QuestCatalogSync {

  private static final Map<UUID, Map<ResourceLocation, QuestDisplayCatalogEntry>> sentCatalogs =
      new ConcurrentHashMap<>();
  private static final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
  private static volatile boolean allDirty;

  private QuestCatalogSync() {}

  public static void sendInitial(ServerPlayer player, PlayerState playerState) {
    Map<ResourceLocation, QuestDisplayCatalogEntry> catalog = catalogFor(player, playerState);
    sentCatalogs.put(player.getUUID(), catalog);
    dirtyPlayers.remove(player.getUUID());

    List<List<QuestDisplayCatalogEntry>> pages =
        Lists.partition(
            List.copyOf(catalog.values()), QuestDisplayCatalogResetPacket.MAXIMUM_ENTRIES);
    NetworkHandlerManager.sendToPlayer(
        player, new QuestDisplayCatalogResetPacket(pages.isEmpty() ? List.of() : pages.get(0)));
    for (int i = 1; i < pages.size(); i++) {
      NetworkHandlerManager.sendToPlayer(
          player, new QuestDisplayCatalogUpsertPacket(pages.get(i)));
    }
  }

  public static void sendQuest(
      ServerPlayer player, PlayerState playerState, ResourceLocation questId) {
    Map<ResourceLocation, QuestDisplayCatalogEntry> sentCatalog =
        sentCatalogs.computeIfAbsent(player.getUUID(), playerUuid -> new LinkedHashMap<>());
    QuestDefinition definition =
        QuestContentRegistry.get(questId)
            .filter(quest -> QuestDisplayCatalogService.isVisible(player, playerState, quest))
            .orElse(null);
    if (definition == null) {
      if (sentCatalog.remove(questId) != null) {
        NetworkHandlerManager.sendToPlayer(
            player, new QuestDisplayCatalogRemovePacket(List.of(questId)));
      }
      return;
    }

    QuestDisplayCatalogEntry entry =
        QuestDisplayCatalogService.buildEntry(player, playerState, definition);
    if (!entry.equals(sentCatalog.put(questId, entry))) {
      NetworkHandlerManager.sendToPlayer(
          player, new QuestDisplayCatalogUpsertPacket(List.of(entry)));
    }
  }

  public static void sendChanges(ServerPlayer player, PlayerState playerState) {
    Map<ResourceLocation, QuestDisplayCatalogEntry> catalog = catalogFor(player, playerState);
    Map<ResourceLocation, QuestDisplayCatalogEntry> previousCatalog =
        sentCatalogs.put(player.getUUID(), catalog);
    SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> delta =
        SnapshotDelta.between(previousCatalog != null ? previousCatalog : Map.of(), catalog);

    for (List<ResourceLocation> page :
        Lists.partition(delta.removed(), QuestDisplayCatalogRemovePacket.MAXIMUM_ENTRIES)) {
      NetworkHandlerManager.sendToPlayer(player, new QuestDisplayCatalogRemovePacket(page));
    }
    for (List<QuestDisplayCatalogEntry> page :
        Lists.partition(delta.changed(), QuestDisplayCatalogResetPacket.MAXIMUM_ENTRIES)) {
      NetworkHandlerManager.sendToPlayer(player, new QuestDisplayCatalogUpsertPacket(page));
    }
  }

  public static void markDirty(UUID playerUuid) {
    dirtyPlayers.add(playerUuid);
  }

  public static void markAllDirty() {
    allDirty = true;
  }

  public static void handleServerTick(MinecraftServer server) {
    boolean syncAll = allDirty;
    allDirty = false;
    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
      if (dirtyPlayers.remove(player.getUUID()) || syncAll) {
        PlayerStateService.get(player.getUUID())
            .ifPresent(playerState -> sendChanges(player, playerState));
      }
    }
    dirtyPlayers.clear();
  }

  public static void forget(UUID playerUuid) {
    sentCatalogs.remove(playerUuid);
    dirtyPlayers.remove(playerUuid);
  }

  public static void clearAll() {
    sentCatalogs.clear();
    dirtyPlayers.clear();
    allDirty = false;
  }

  private static Map<ResourceLocation, QuestDisplayCatalogEntry> catalogFor(
      ServerPlayer player, PlayerState playerState) {
    Map<ResourceLocation, QuestDisplayCatalogEntry> catalog = new LinkedHashMap<>();
    for (QuestDisplayCatalogEntry entry :
        QuestDisplayCatalogService.visibleCatalog(player, playerState)) {
      catalog.put(entry.questId(), entry);
    }
    return catalog;
  }
}
