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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerStatePersistenceTest {

  private static final UUID PLAYER = UUID.fromString("33333333-3333-3333-3333-333333333333");
  private static final UUID NPC = UUID.fromString("44444444-4444-4444-4444-444444444444");
  private static final FactValue COINS = FactValue.of(5L);

  @TempDir Path temporaryDirectory;

  private static void setCoins(UUID ownerUuid) {
    PlayerStateService.setFact(ownerUuid, FactScope.PLAYER, "coins", COINS);
  }

  @AfterEach
  void tearDown() {
    PlayerStatePersistence.clear();
    PlayerStateService.onServerStopped(null);
  }

  @Test
  void progressSurvivesLogoutAndLogin() {
    PlayerStatePersistence.load(this.temporaryDirectory, PLAYER);
    setCoins(PLAYER);

    PlayerStatePersistence.unload(this.temporaryDirectory, PLAYER);
    assertFalse(PlayerStateService.isLoaded(PLAYER));
    PlayerStatePersistence.load(this.temporaryDirectory, PLAYER);

    assertEquals(
        Optional.of(COINS), PlayerStateService.getFact(PLAYER, FactScope.PLAYER, "coins"));
  }

  @Test
  void periodicSaveWritesChangedPlayersAndKeepsThemLoaded() {
    PlayerStatePersistence.load(this.temporaryDirectory, PLAYER);
    PlayerStatePersistence.saveAll(this.temporaryDirectory);
    Path dataFile = PlayerStatePersistence.dataFile(this.temporaryDirectory, PLAYER);
    assertFalse(Files.exists(dataFile), "Unchanged state must not be written");

    setCoins(PLAYER);
    PlayerStatePersistence.saveAll(this.temporaryDirectory);

    assertTrue(Files.exists(dataFile));
    assertTrue(PlayerStateService.isLoaded(PLAYER));
  }

  @Test
  void statesLoadedByOtherModsStayDirtyForTheirOwner() {
    PlayerStateService.onPlayerDataLoaded(NPC, new CompoundTag());
    setCoins(NPC);

    PlayerStatePersistence.saveAll(this.temporaryDirectory);

    assertFalse(Files.exists(PlayerStatePersistence.dataFile(this.temporaryDirectory, NPC)));
    assertNotNull(PlayerStateService.getPlayerDataForSave(NPC));
  }

  @Test
  void failedLogoutSaveIsRetriedByTheNextPeriodicSave() throws IOException {
    Path blockedDirectory = this.temporaryDirectory.resolve("blocked");
    PlayerStatePersistence.load(blockedDirectory, PLAYER);
    setCoins(PLAYER);
    Files.writeString(blockedDirectory, "a file where the directory should be");

    PlayerStatePersistence.unload(blockedDirectory, PLAYER);
    assertTrue(PlayerStateService.isLoaded(PLAYER));

    Files.delete(blockedDirectory);
    PlayerStatePersistence.saveAll(blockedDirectory);

    assertFalse(PlayerStateService.isLoaded(PLAYER));
    assertTrue(Files.exists(PlayerStatePersistence.dataFile(blockedDirectory, PLAYER)));
  }

  @Test
  void saveIntervalMatchesTheVanillaAutosaveTick() {
    assertTrue(PlayerStatePersistence.isSaveDue(6000, 300));
    assertFalse(PlayerStatePersistence.isSaveDue(5980, 300));
    assertFalse(PlayerStatePersistence.isSaveDue(6000, 0));
  }
}
