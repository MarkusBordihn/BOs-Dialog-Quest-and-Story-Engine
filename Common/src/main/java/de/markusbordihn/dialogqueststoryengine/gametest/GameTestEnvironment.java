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

package de.markusbordihn.dialogqueststoryengine.gametest;

import de.markusbordihn.dialogqueststoryengine.config.FeedbackConfig;
import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.debug.ExecutionTraceService;
import de.markusbordihn.dialogqueststoryengine.network.NetworkMessageRecord;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class GameTestEnvironment implements AutoCloseable {

  private final GameTestHelper helper;
  private final List<ServerPlayer> players = new ArrayList<>();
  private final RecordingServerPlayer player;
  private final CapturingNetworkTestHandler network;

  private GameTestEnvironment(GameTestHelper helper) {
    this.helper = helper;
    this.player = this.addPlayer();
    this.network = CapturingNetworkTestHandler.install();
  }

  public static GameTestEnvironment open(GameTestHelper helper) {
    return new GameTestEnvironment(helper);
  }

  public RecordingServerPlayer addPlayer() {
    RecordingServerPlayer addedPlayer = GameTestHelpers.mockConnectedServerPlayer(this.helper);
    PlayerStateService.onPlayerDataLoaded(addedPlayer.getUUID(), new CompoundTag());
    addedPlayer.messages().clear();
    this.players.add(addedPlayer);
    return addedPlayer;
  }

  public RecordingServerPlayer player() {
    return this.player;
  }

  public MinecraftServer server() {
    return this.player.server;
  }

  public CapturingNetworkTestHandler network() {
    return this.network;
  }

  public PlayerState playerState() {
    return PlayerStateService.get(this.player.getUUID()).orElseThrow();
  }

  public void setFact(String key, FactValue value) {
    PlayerStateService.setFact(this.player.getUUID(), FactScope.PLAYER, key, value);
  }

  public Optional<FactValue> fact(String key) {
    return PlayerStateService.getFact(this.player.getUUID(), FactScope.PLAYER, key);
  }

  public <T extends NetworkMessageRecord> T lastPacket(Class<T> type) {
    return this.network.last(type);
  }

  public void assertTrue(String message, boolean condition) {
    GameTestHelpers.assertTrue(this.helper, message, condition);
  }

  public void assertMessage(String message, RecordingServerPlayer receiver, String fragment) {
    this.assertTrue(
        message + " (expected '" + fragment + "' in " + receiver.messages() + ")",
        receiver.hasMessage(fragment));
  }

  public void assertEquals(String message, Object expected, Object actual) {
    GameTestHelpers.assertEquals(this.helper, message, expected, actual);
  }

  @Override
  public void close() {
    this.network.restore();
    SessionManager.invalidateAll();
    InteractionSavedData.get(this.server()).clearAll();
    MarkerSavedData markerSavedData = MarkerSavedData.get(this.server());
    markerSavedData.all().forEach(definition -> markerSavedData.remove(definition.id()));
    SecurityConfig.configure(false, List.of(), 2);
    MarkersConfig.configure(true, true, 64);
    FeedbackConfig.configure(true, false);
    for (ServerPlayer createdPlayer : this.players) {
      ExecutionTraceService.clear(createdPlayer.getUUID());
      PlayerStateService.onPlayerLoggedOut(createdPlayer.getUUID());
    }
    PlayerStateEvents.clearAll();
  }
}
