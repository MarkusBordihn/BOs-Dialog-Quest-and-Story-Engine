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

package de.markusbordihn.dialogqueststoryengine.server;

import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.debug.ExecutionTraceService;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionEvents;
import de.markusbordihn.dialogqueststoryengine.marker.MarkerSync;
import de.markusbordihn.dialogqueststoryengine.network.C2SRateLimiter;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepEvents;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.state.LoginProgressSync;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStatePersistence;
import de.markusbordihn.dialogqueststoryengine.state.QuestCatalogSync;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class PlayerLifecycle {

  private PlayerLifecycle() {}

  public static void handleJoin(ServerPlayer player) {
    PlayerStatePersistence.load(
        PlayerStatePersistence.directory(player.server), player.getUUID());
    LoginProgressSync.send(player);
    MarkerSync.sendInitial(player);
    QuestService.applyPendingCompletionActions(player);
    InteractionEvents.handlePlayerJoin(player);
  }

  public static void handleLeave(ServerPlayer player) {
    UUID playerUuid = player.getUUID();
    QuestStepEvents.flushItemPickups(playerUuid);
    PlayerStatePersistence.unload(PlayerStatePersistence.directory(player.server), playerUuid);
    SessionManager.invalidatePlayerSessions(playerUuid);
    C2SRateLimiter.clear(playerUuid);
    QuestStepEvents.forget(playerUuid);
    QuestCatalogSync.forget(playerUuid);
    MarkerSync.forget(playerUuid);
    InteractionEvents.handlePlayerLeave(player);
    ExecutionTraceService.clear(playerUuid);
  }

  public static void handleContextChanged(ServerPlayer player) {
    SessionManager.closePlayerSessions(player, SessionCloseReason.CONTEXT_CHANGED);
  }
}
