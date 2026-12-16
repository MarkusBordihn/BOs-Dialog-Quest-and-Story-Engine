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

import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionType;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.CloseSessionPacket;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

final class SessionStore {

  private static final ConcurrentHashMap<UUID, Session> sessionsById = new ConcurrentHashMap<>();
  private static final ConcurrentHashMap<UUID, EnumMap<SessionType, Session>> sessionsByPlayer =
      new ConcurrentHashMap<>();

  private SessionStore() {}

  static Session find(UUID sessionId) {
    return sessionsById.get(sessionId);
  }

  static List<Session> all() {
    return List.copyOf(sessionsById.values());
  }

  static List<Session> ofPlayer(UUID playerUuid) {
    EnumMap<SessionType, Session> playerSessions = sessionsByPlayer.get(playerUuid);
    return playerSessions == null ? List.of() : List.copyOf(playerSessions.values());
  }

  static void register(Session session) {
    sessionsById.put(session.sessionId(), session);
    sessionsByPlayer
        .computeIfAbsent(session.ownerPlayerUuid(), ignored -> new EnumMap<>(SessionType.class))
        .put(session.sessionType(), session);
  }

  static void closeExisting(
      ServerPlayer player, SessionType sessionType, SessionCloseReason reason) {
    EnumMap<SessionType, Session> playerSessions = sessionsByPlayer.get(player.getUUID());
    if (playerSessions == null) {
      return;
    }

    Session existing = playerSessions.get(sessionType);
    if (existing != null && existing.isOpen()) {
      close(existing, player, reason);
    }
  }

  static void close(Session session, ServerPlayer player, SessionCloseReason reason) {
    session.close();
    sessionsById.remove(session.sessionId());
    EnumMap<SessionType, Session> playerSessions = sessionsByPlayer.get(session.ownerPlayerUuid());
    if (playerSessions != null) {
      playerSessions.remove(session.sessionType(), session);
      if (playerSessions.isEmpty()) {
        sessionsByPlayer.remove(session.ownerPlayerUuid(), playerSessions);
      }
    }
    NetworkHandlerManager.sendToPlayer(player, new CloseSessionPacket(session.sessionId(), reason));
  }

  static List<Session> invalidatePlayer(UUID playerUuid) {
    EnumMap<SessionType, Session> playerSessions = sessionsByPlayer.remove(playerUuid);
    if (playerSessions == null) {
      return List.of();
    }

    for (Session session : playerSessions.values()) {
      session.invalidate();
      sessionsById.remove(session.sessionId());
    }
    return List.copyOf(playerSessions.values());
  }

  static void clear() {
    sessionsById.clear();
    sessionsByPlayer.clear();
  }

  static boolean isCurrent(Session session) {
    if (!session.isOpen() || sessionsById.get(session.sessionId()) != session) {
      return false;
    }
    EnumMap<SessionType, Session> playerSessions = sessionsByPlayer.get(session.ownerPlayerUuid());
    return playerSessions != null && playerSessions.get(session.sessionType()) == session;
  }
}
