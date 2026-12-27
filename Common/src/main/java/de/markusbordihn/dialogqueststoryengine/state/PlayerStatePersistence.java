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
import de.markusbordihn.dialogqueststoryengine.config.PersistenceConfig;
import de.markusbordihn.dialogqueststoryengine.data.state.PlayerStateLoadResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class PlayerStatePersistence {

  private static final String DIRECTORY_NAME = "dqse_playerdata";
  private static final String FILE_SUFFIX = ".dat";
  private static final int TICKS_PER_SECOND = 20;
  private static final int TICKS_AFTER_VANILLA_AUTOSAVE = 100;
  private static final long SAVE_NANOSECONDS_PER_TICK = 1_000_000;
  private static final int WRITER_IDLE_SECONDS = 10;

  private static final Set<UUID> managedPlayers = ConcurrentHashMap.newKeySet();
  private static final Set<UUID> pendingUnloads = ConcurrentHashMap.newKeySet();
  private static final Set<UUID> pendingBackups = ConcurrentHashMap.newKeySet();
  private static final Set<UUID> queuedSaves = new LinkedHashSet<>();
  private static final Map<UUID, CompletableFuture<Boolean>> runningWrites = new HashMap<>();
  private static final Executor writer =
      new ThreadPoolExecutor(
          0,
          1,
          WRITER_IDLE_SECONDS,
          TimeUnit.SECONDS,
          new LinkedBlockingQueue<>(),
          PlayerStatePersistence::createWriterThread);

  private PlayerStatePersistence() {}

  public static Path directory(MinecraftServer server) {
    return server.getWorldPath(LevelResource.ROOT).resolve(DIRECTORY_NAME);
  }

  public static Path dataFile(Path directory, UUID playerUuid) {
    return directory.resolve(playerUuid + FILE_SUFFIX);
  }

  public static void load(Path directory, UUID playerUuid) {
    finishWrite(playerUuid);
    Path dataFile = dataFile(directory, playerUuid);
    CompoundTag nbt = PlayerStateStorage.read(dataFile, playerUuid);
    pendingUnloads.remove(playerUuid);
    pendingBackups.remove(playerUuid);
    PlayerStateLoadResult result =
        PlayerStateService.onPlayerDataLoaded(playerUuid, nbt != null ? nbt : new CompoundTag());
    if (result == PlayerStateLoadResult.NEWER_SCHEMA) {
      managedPlayers.remove(playerUuid);
      return;
    }

    managedPlayers.add(playerUuid);
    boolean backupFailed =
        result == PlayerStateLoadResult.UNDECODABLE
            ? !PlayerStateStorage.moveUnreadableFileAside(dataFile)
            : nbt == null && Files.exists(dataFile);
    if (backupFailed) {
      pendingBackups.add(playerUuid);
    }
  }

  public static void unload(Path directory, UUID playerUuid) {
    save(directory, playerUuid);
    PlayerStateService.onPlayerLoggedOut(playerUuid);
    if (PlayerStateService.isLoaded(playerUuid)) {
      pendingUnloads.add(playerUuid);
      return;
    }

    managedPlayers.remove(playerUuid);
    pendingUnloads.remove(playerUuid);
  }

  public static void saveAll(Path directory) {
    queuedSaves.clear();
    // PlayerStateService.markPlayerDataSaved would clear the dirty flag of states other mods own.
    for (UUID playerUuid : List.copyOf(managedPlayers)) {
      saveOrUnload(directory, playerUuid);
    }
  }

  public static void clear() {
    List.copyOf(runningWrites.keySet()).forEach(PlayerStatePersistence::finishWrite);
    queuedSaves.clear();
    managedPlayers.clear();
    pendingUnloads.clear();
    pendingBackups.clear();
  }

  public static boolean isSaveDue(int tickCount, int intervalSeconds) {
    if (intervalSeconds <= 0) {
      return false;
    }

    int intervalTicks = intervalSeconds * TICKS_PER_SECOND;
    return tickCount % intervalTicks == Math.min(TICKS_AFTER_VANILLA_AUTOSAVE, intervalTicks / 2);
  }

  public static void handleServerTick(MinecraftServer server) {
    if (isSaveDue(server.getTickCount(), PersistenceConfig.getSaveIntervalSeconds())) {
      queueSaves();
    }
    saveQueuedPlayers(directory(server));
  }

  static void queueSaves() {
    queuedSaves.addAll(managedPlayers);
  }

  static void saveQueuedPlayers(Path directory) {
    finishCompletedWrites();
    long startTime = System.nanoTime();
    Iterator<UUID> queuedPlayers = queuedSaves.iterator();
    while (queuedPlayers.hasNext()
        && System.nanoTime() - startTime < SAVE_NANOSECONDS_PER_TICK) {
      UUID playerUuid = queuedPlayers.next();
      queuedPlayers.remove();
      saveInBackground(directory, playerUuid);
    }
  }

  public static boolean isWriting(UUID playerUuid) {
    CompletableFuture<Boolean> write = runningWrites.get(playerUuid);
    return write != null && !write.isDone();
  }

  private static void saveInBackground(Path directory, UUID playerUuid) {
    if (pendingUnloads.contains(playerUuid) || pendingBackups.contains(playerUuid)) {
      saveOrUnload(directory, playerUuid);
      return;
    }
    if (runningWrites.containsKey(playerUuid) || !managedPlayers.contains(playerUuid)) {
      return;
    }

    CompoundTag nbt = PlayerStateService.getPlayerDataForSave(playerUuid);
    if (nbt == null) {
      return;
    }

    Path dataFile = dataFile(directory, playerUuid);
    PlayerStateService.markPlayerDataSaved(playerUuid);
    runningWrites.put(
        playerUuid,
        CompletableFuture.supplyAsync(
                () -> PlayerStateStorage.write(dataFile, nbt, playerUuid), writer)
            .exceptionally(exception -> false));
  }

  private static void finishCompletedWrites() {
    if (runningWrites.isEmpty()) {
      return;
    }

    runningWrites.entrySet().stream()
        .filter(write -> write.getValue().isDone())
        .map(Map.Entry::getKey)
        .toList()
        .forEach(PlayerStatePersistence::finishWrite);
  }

  private static void finishWrite(UUID playerUuid) {
    CompletableFuture<Boolean> write = runningWrites.remove(playerUuid);
    if (write != null && !write.join()) {
      PlayerStateService.get(playerUuid).ifPresent(PlayerState::markDirty);
    }
  }

  private static void saveOrUnload(Path directory, UUID playerUuid) {
    if (pendingUnloads.contains(playerUuid)) {
      unload(directory, playerUuid);
    } else {
      save(directory, playerUuid);
    }
  }

  private static void save(Path directory, UUID playerUuid) {
    finishWrite(playerUuid);
    CompoundTag nbt = PlayerStateService.getPlayerDataForSave(playerUuid);
    if (nbt == null || !managedPlayers.contains(playerUuid)) {
      return;
    }

    Path dataFile = dataFile(directory, playerUuid);
    if (pendingBackups.contains(playerUuid)) {
      if (Files.exists(dataFile) && !PlayerStateStorage.moveUnreadableFileAside(dataFile)) {
        return;
      }
      pendingBackups.remove(playerUuid);
    }

    if (PlayerStateStorage.write(dataFile, nbt, playerUuid)) {
      PlayerStateService.markPlayerDataSaved(playerUuid);
    }
  }

  private static Thread createWriterThread(Runnable task) {
    Thread thread = new Thread(task, Constants.MOD_ID + "-player-state-writer");
    thread.setDaemon(true);
    return thread;
  }
}
