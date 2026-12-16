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

import de.markusbordihn.dialogqueststoryengine.config.PersistenceConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class PlayerStatePersistence {

  private static final String DIRECTORY_NAME = "dqse_playerdata";
  private static final String FILE_SUFFIX = ".dat";
  private static final int TICKS_PER_SECOND = 20;

  private static final Set<UUID> managedPlayers = ConcurrentHashMap.newKeySet();
  private static final Set<UUID> pendingUnloads = ConcurrentHashMap.newKeySet();

  private PlayerStatePersistence() {}

  public static Path directory(MinecraftServer server) {
    return server.getWorldPath(LevelResource.ROOT).resolve(DIRECTORY_NAME);
  }

  public static Path dataFile(Path directory, UUID playerUuid) {
    return directory.resolve(playerUuid + FILE_SUFFIX);
  }

  public static void load(Path directory, UUID playerUuid) {
    CompoundTag nbt = PlayerStateStorage.read(dataFile(directory, playerUuid), playerUuid);
    managedPlayers.add(playerUuid);
    pendingUnloads.remove(playerUuid);
    PlayerStateService.onPlayerDataLoaded(playerUuid, nbt != null ? nbt : new CompoundTag());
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
    // PlayerStateService.markPlayerDataSaved would clear the dirty flag of states other mods own.
    for (UUID playerUuid : List.copyOf(managedPlayers)) {
      if (pendingUnloads.contains(playerUuid)) {
        unload(directory, playerUuid);
      } else {
        save(directory, playerUuid);
      }
    }
  }

  public static void clear() {
    managedPlayers.clear();
    pendingUnloads.clear();
  }

  public static boolean isSaveDue(int tickCount, int intervalSeconds) {
    return intervalSeconds > 0 && tickCount % (intervalSeconds * TICKS_PER_SECOND) == 0;
  }

  public static void handleServerTick(MinecraftServer server) {
    if (isSaveDue(server.getTickCount(), PersistenceConfig.getSaveIntervalSeconds())) {
      saveAll(directory(server));
    }
  }

  private static void save(Path directory, UUID playerUuid) {
    CompoundTag nbt = PlayerStateService.getPlayerDataForSave(playerUuid);
    if (nbt != null
        && PlayerStateStorage.write(dataFile(directory, playerUuid), nbt, playerUuid)) {
      PlayerStateService.markPlayerDataSaved(playerUuid);
    }
  }
}
