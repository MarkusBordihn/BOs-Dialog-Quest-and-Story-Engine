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

package de.markusbordihn.dialogqueststoryengine.marker;

import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.marker.MarkerSyncPacket;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

public final class MarkerSync {

  private static final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
  private static final Map<UUID, Map<ResourceLocation, ClientMarker>> sentMarkers =
      new ConcurrentHashMap<>();
  private static final Map<UUID, MarkerViewpoint> viewpoints = new ConcurrentHashMap<>();
  private static volatile boolean allDirty;
  private static volatile long lastSavedDataVersion = -1;

  private MarkerSync() {}

  public static void register() {
    PlayerStateEvents.addFactChangedListener(
        (playerUuid, scope, key, value) -> markDirty(playerUuid));
    PlayerStateEvents.addQuestChangedListener((playerUuid, change) -> markDirty(playerUuid));
    PlayerStateEvents.addStepProgressedListener(
        (playerUuid, questId, stepId, stepProgress) -> markDirty(playerUuid));
    PlayerStateEvents.addStoryUnlockedListener((playerUuid, storyId) -> markDirty(playerUuid));
    PlayerStateEvents.addStoryReadListener((playerUuid, storyId) -> markDirty(playerUuid));
  }

  public static void markDirty(UUID playerUuid) {
    dirtyPlayers.add(playerUuid);
  }

  public static void markAllDirty() {
    allDirty = true;
  }

  public static void handleServerTick(MinecraftServer server) {
    if (!MarkersConfig.isMarkersEnabled()) {
      return;
    }

    long savedDataVersion = MarkerSavedData.get(server).getSyncVersion();
    if (savedDataVersion != lastSavedDataVersion) {
      lastSavedDataVersion = savedDataVersion;
      allDirty = true;
    }

    boolean syncAll = allDirty;
    allDirty = false;
    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
      boolean dirty = dirtyPlayers.remove(player.getUUID());
      PlayerState playerState = PlayerStateService.get(player.getUUID()).orElse(null);
      if (playerState == null) {
        continue;
      }

      MarkerViewpoint viewpoint = MarkerViewpoint.of(player, playerState);
      if (syncAll || dirty || !viewpoint.equals(viewpoints.get(player.getUUID()))) {
        sendChanges(player, playerState, viewpoint, false);
      }
    }
    dirtyPlayers.clear();
  }

  public static void sendInitial(ServerPlayer player) {
    if (!MarkersConfig.isMarkersEnabled()) {
      return;
    }

    PlayerStateService.get(player.getUUID())
        .ifPresent(
            playerState ->
                sendChanges(player, playerState, MarkerViewpoint.of(player, playerState), true));
  }

  public static void forget(UUID playerUuid) {
    dirtyPlayers.remove(playerUuid);
    sentMarkers.remove(playerUuid);
    viewpoints.remove(playerUuid);
  }

  public static void clearAll() {
    dirtyPlayers.clear();
    sentMarkers.clear();
    viewpoints.clear();
    MarkerService.clearIndex();
    allDirty = false;
    lastSavedDataVersion = -1;
  }

  private static void sendChanges(
      ServerPlayer player, PlayerState playerState, MarkerViewpoint viewpoint, boolean reset) {
    Map<ResourceLocation, ClientMarker> currentMarkers = new LinkedHashMap<>();
    for (ClientMarker marker : MarkerService.visibleMarkersFor(player, playerState)) {
      currentMarkers.put(marker.id(), marker);
    }

    Map<ResourceLocation, ClientMarker> previousMarkers =
        reset ? Map.of() : sentMarkers.getOrDefault(player.getUUID(), Map.of());
    sentMarkers.put(player.getUUID(), currentMarkers);
    viewpoints.put(player.getUUID(), viewpoint);

    SnapshotDelta<ResourceLocation, ClientMarker> delta =
        SnapshotDelta.between(previousMarkers, currentMarkers);
    for (MarkerSyncPacket packet :
        MarkerSyncPacket.paged(reset, delta.changed(), delta.removed())) {
      NetworkHandlerManager.sendToPlayer(player, packet);
    }
  }

  private record MarkerViewpoint(
      ResourceLocation dimension,
      ChunkPos chunkPos,
      Set<WorldStateCondition> fulfilledWorldStateConditions) {

    private static MarkerViewpoint of(ServerPlayer player, PlayerState playerState) {
      return new MarkerViewpoint(
          player.level().dimension().location(),
          player.chunkPosition(),
          MarkerService.fulfilledWorldStateConditions(player, playerState));
    }
  }
}
