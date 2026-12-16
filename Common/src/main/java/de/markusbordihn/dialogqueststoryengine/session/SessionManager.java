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

package de.markusbordihn.dialogqueststoryengine.session;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.debug.TraceEventType;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.CloseSessionPacket;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class SessionManager {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final long MAX_SESSION_AGE_MS = TimeUnit.MINUTES.toMillis(15);

  private SessionManager() {}

  public static DialogSession openDialogSession(
      ServerPlayer player, ResourceLocation dialogId, Optional<String> startNodeOverride) {
    return DialogSessionFlow.open(player, dialogId, startNodeOverride);
  }

  public static InteractiveStorySession openStorySession(
      ServerPlayer player, ResourceLocation storyId) {
    return StorySessionFlow.open(player, storyId);
  }

  public static void submitChoice(
      ServerPlayer player, UUID sessionId, String choiceId, int clientRevision) {
    Session session = SessionStore.find(sessionId);
    if (session == null) {
      SessionSupport.reject(player, sessionId, SessionRejectionReason.UNKNOWN_SESSION);
      return;
    }

    if (!session.ownerPlayerUuid().equals(player.getUUID())) {
      log.warn(
          "{} submitChoice: player {} attempted to submit choice for session owned by {}",
          Constants.LOG_PREFIX,
          player.getName().getString(),
          session.ownerPlayerUuid());
      SessionSupport.reject(player, sessionId, SessionRejectionReason.WRONG_OWNER);
      return;
    }

    if (!session.isOpen()) {
      SessionSupport.reject(player, sessionId, SessionRejectionReason.SESSION_CLOSED);
      return;
    }

    if (isExpired(session)) {
      SessionStore.close(session, player, SessionCloseReason.TIMEOUT);
      return;
    }

    if (clientRevision != session.revision()) {
      SessionSupport.reject(player, sessionId, SessionRejectionReason.STALE_REVISION);
      return;
    }

    if (session instanceof DialogSession dialogSession) {
      SessionSupport.recordTrace(
          player,
          session,
          dialogSession.dialogId(),
          TraceEventType.CHOICE_SUBMITTED,
          Optional.of(choiceId));
      DialogSessionFlow.submitChoice(player, dialogSession, choiceId);
    } else if (session instanceof InteractiveStorySession storySession) {
      SessionSupport.recordTrace(
          player,
          session,
          storySession.storyId(),
          TraceEventType.CHOICE_SUBMITTED,
          Optional.of(choiceId));
      StorySessionFlow.submitChoice(player, storySession, choiceId);
    }
  }

  public static void closeSession(ServerPlayer player, UUID sessionId) {
    Session session = SessionStore.find(sessionId);
    if (session == null || !session.isOpen()) {
      return;
    }

    if (!session.ownerPlayerUuid().equals(player.getUUID())) {
      log.warn(
          "{} closeSession: player {} attempted to close session owned by {}",
          Constants.LOG_PREFIX,
          player.getName().getString(),
          session.ownerPlayerUuid());
      return;
    }

    SessionStore.close(session, player, SessionCloseReason.PLAYER_CLOSED);
  }

  public static void invalidatePlayerSessions(UUID playerUuid) {
    List<Session> invalidatedSessions = SessionStore.invalidatePlayer(playerUuid);
    if (!invalidatedSessions.isEmpty()) {
      log.debug(
          "{} Invalidated {} session(s) for disconnected player {}.",
          Constants.LOG_PREFIX,
          invalidatedSessions.size(),
          playerUuid);
    }
  }

  public static void closePlayerSessions(ServerPlayer player, SessionCloseReason reason) {
    for (Session session : SessionStore.ofPlayer(player.getUUID())) {
      if (session.isOpen()) {
        SessionStore.close(session, player, reason);
      }
    }
  }

  public static void expireSessions(MinecraftServer server) {
    for (Session session : SessionStore.all()) {
      if (!session.isOpen() || !isExpired(session)) {
        continue;
      }
      ServerPlayer player = server.getPlayerList().getPlayer(session.ownerPlayerUuid());
      if (player != null) {
        SessionStore.close(session, player, SessionCloseReason.TIMEOUT);
      } else {
        invalidatePlayerSessions(session.ownerPlayerUuid());
      }
    }
  }

  public static void invalidateAll() {
    List<Session> sessions = SessionStore.all();
    if (sessions.isEmpty()) {
      return;
    }

    MinecraftServer server = ServerEvents.getServer();
    for (Session session : sessions) {
      if (!session.isOpen()) {
        continue;
      }

      session.invalidate();
      if (server != null) {
        ServerPlayer player = server.getPlayerList().getPlayer(session.ownerPlayerUuid());
        if (player != null) {
          NetworkHandlerManager.sendToPlayer(
              player, new CloseSessionPacket(session.sessionId(), SessionCloseReason.RELOAD));
        }
      }
    }
    SessionStore.clear();
    log.info("{} Invalidated all sessions.", Constants.LOG_PREFIX);
  }

  private static boolean isExpired(Session session) {
    return System.currentTimeMillis() - session.openedAtMs() >= MAX_SESSION_AGE_MS;
  }
}
