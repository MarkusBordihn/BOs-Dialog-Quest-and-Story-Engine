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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.data.state.PlayerStateLoadResult;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestChangeResult;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class PlayerStateService {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final ConcurrentHashMap<UUID, PlayerState> cache = new ConcurrentHashMap<>();

  private PlayerStateService() {}

  public static PlayerStateLoadResult onPlayerDataLoaded(UUID playerUuid, CompoundTag nbt) {
    PlayerStateLoadResult result = PlayerStateLoadResult.LOADED;
    PlayerState playerState;
    try {
      if (PlayerStateCodec.hasNewerSchema(nbt)) {
        log.error(
            "{} Refused player state for {}: it was saved by a newer mod version.",
            Constants.LOG_PREFIX,
            playerUuid);
        return PlayerStateLoadResult.NEWER_SCHEMA;
      }
      playerState = PlayerStateCodec.fromNbt(nbt, playerUuid);
    } catch (RuntimeException exception) {
      log.error(
          "{} Failed to decode player state for {}, starting with an empty state: {}",
          Constants.LOG_PREFIX,
          playerUuid,
          exception.getMessage());
      result = PlayerStateLoadResult.UNDECODABLE;
      playerState = new PlayerState(playerUuid);
    }

    PlayerState retainedState = cache.get(playerUuid);
    if (retainedState != null && retainedState.isDirty()) {
      log.warn(
          "{} Retaining unsaved player state for {} instead of replacing it from disk.",
          Constants.LOG_PREFIX,
          playerUuid);
      playerState = retainedState;
    } else {
      cache.put(playerUuid, playerState);
    }
    PlayerStateEvents.firePlayerStateLoaded(playerUuid, playerState);
    log.debug("{} Loaded player state for {}.", Constants.LOG_PREFIX, playerUuid);
    return result;
  }

  public static CompoundTag getPlayerDataForSave(UUID playerUuid) {
    PlayerState playerState = cache.get(playerUuid);
    if (playerState == null) {
      return null;
    }
    if (!playerState.isDirty()) {
      return null;
    }
    return PlayerStateCodec.toNbt(playerState);
  }

  public static void markPlayerDataSaved(UUID playerUuid) {
    PlayerState playerState = cache.get(playerUuid);
    if (playerState != null) {
      playerState.clearDirty();
    }
  }

  public static void onPlayerLoggedOut(UUID playerUuid) {
    PlayerState playerState = cache.get(playerUuid);
    if (playerState != null && playerState.isDirty()) {
      log.warn(
          "{} Retaining unsaved player state for {} after logout.",
          Constants.LOG_PREFIX,
          playerUuid);
      return;
    }
    cache.remove(playerUuid);
    log.debug("{} Evicted player state cache for {}.", Constants.LOG_PREFIX, playerUuid);
  }

  public static void onServerStopped(MinecraftServer server) {
    log.info(
        "{} Server stopped - clearing player state cache ({} entries).",
        Constants.LOG_PREFIX,
        cache.size());
    cache.clear();
  }

  public static Optional<PlayerState> get(UUID playerUuid) {
    return Optional.ofNullable(cache.get(playerUuid));
  }

  public static boolean isLoaded(UUID playerUuid) {
    return cache.containsKey(playerUuid);
  }

  public static Optional<QuestProgress> startQuest(UUID playerUuid, ResourceLocation questId) {
    if (!cache.containsKey(playerUuid)) {
      log.warn(
          "{} Cannot start quest {} - player {} not loaded.",
          Constants.LOG_PREFIX,
          questId,
          playerUuid);
      return Optional.empty();
    }
    return QuestService.startQuest(playerUuid, questId).map(QuestChangeResult::questProgress);
  }

  public static Optional<QuestProgress> completeQuest(UUID playerUuid, ResourceLocation questId) {
    return QuestService.completeQuest(playerUuid, questId).map(QuestChangeResult::questProgress);
  }

  public static Optional<StepProgress> progressStep(
      UUID playerUuid, ResourceLocation questId, String stepId, int delta) {
    return QuestService.progressStep(playerUuid, questId, stepId, delta)
        .map(result -> result.questProgress().steps().get(stepId));
  }

  public static void setFact(UUID playerUuid, FactScope scope, String key, FactValue value) {
    PlayerState playerState = cache.get(playerUuid);
    if (playerState != null) {
      setFact(playerState, scope, key, value);
    }
  }

  public static void setFact(
      PlayerState playerState, FactScope scope, String key, FactValue value) {
    if (value.equals(playerState.getFact(scope, key))) {
      return;
    }

    playerState.setFact(scope, key, value);
    PlayerStateEvents.fireFactChanged(playerState.playerUuid(), scope, key, value);
  }

  public static Optional<FactValue> getFact(UUID playerUuid, FactScope scope, String key) {
    PlayerState playerState = cache.get(playerUuid);
    if (playerState == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(playerState.getFact(scope, key));
  }

  public static boolean removeFact(UUID playerUuid, FactScope scope, String key) {
    PlayerState playerState = cache.get(playerUuid);
    return playerState != null && removeFact(playerState, scope, key);
  }

  public static boolean removeFact(PlayerState playerState, FactScope scope, String key) {
    if (!playerState.hasFact(scope, key)) {
      return false;
    }

    playerState.removeFact(scope, key);
    PlayerStateEvents.fireFactChanged(playerState.playerUuid(), scope, key, null);
    return true;
  }

  public static int removeFactsWithPrefix(
      PlayerState playerState, FactScope scope, String keyPrefix) {
    List<String> matchingKeys =
        playerState.factsForScope(scope).keySet().stream()
            .filter(key -> key.startsWith(keyPrefix))
            .toList();
    matchingKeys.forEach(key -> removeFact(playerState, scope, key));
    return matchingKeys.size();
  }
}
