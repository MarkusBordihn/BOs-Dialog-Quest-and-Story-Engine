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
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.marker.MarkerSyncPacket;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class MarkerSync {

  private static final Map<UUID, PlayerMarkers> sentMarkers = new HashMap<>();

  private MarkerSync() {}

  public static void sendChanges(ServerPlayer player) {
    if (!MarkersConfig.isMarkersEnabled()) {
      return;
    }

    PlayerStateService.get(player.getUUID())
        .ifPresent(playerState -> sendChanges(player, playerState, false));
  }

  public static void sendInitial(ServerPlayer player) {
    if (!MarkersConfig.isMarkersEnabled()) {
      return;
    }

    forget(player.getUUID());
    PlayerStateService.get(player.getUUID())
        .ifPresent(playerState -> sendChanges(player, playerState, true));
  }

  public static void forget(UUID playerUuid) {
    PlayerMarkers forgottenMarkers = sentMarkers.remove(playerUuid);
    if (forgottenMarkers != null) {
      forgottenMarkers.close();
    }
  }

  public static void clearAll() {
    sentMarkers.values().forEach(PlayerMarkers::close);
    sentMarkers.clear();
    MarkerService.clearIndex();
  }

  private static void sendChanges(ServerPlayer player, PlayerState playerState, boolean reset) {
    SnapshotDelta<ResourceLocation, ClientMarker> delta =
        sentMarkers
            .computeIfAbsent(player.getUUID(), playerUuid -> new PlayerMarkers())
            .applyChanges(player, playerState);
    for (MarkerSyncPacket packet :
        MarkerSyncPacket.paged(reset, delta.changed(), delta.removed())) {
      NetworkHandlerManager.sendToPlayer(player, packet);
    }
  }
}
