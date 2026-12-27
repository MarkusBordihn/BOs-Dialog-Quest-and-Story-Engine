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

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.condition.WeatherState;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.debug.ExecutionTraceService;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.ExperienceLevelCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.TimeOfDayCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.WeatherCondition;
import de.markusbordihn.dialogqueststoryengine.marker.MarkerSync;
import de.markusbordihn.dialogqueststoryengine.network.message.EditorContentMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.marker.MarkerSyncPacket;
import de.markusbordihn.dialogqueststoryengine.server.EditorContentSync;
import de.markusbordihn.dialogqueststoryengine.server.PlayerLifecycle;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class PlayerSyncGameTestHelper {

  private static final String RELOG_FACT = "test.survives_relog";
  private static final int FAR_AWAY_BLOCKS = 4096;
  private static final int NOON = 6000;
  private static final int NIGHT_START = 13000;
  private static final int NIGHT_END = 23000;
  private static final int REQUIRED_LEVEL = 5;

  private PlayerSyncGameTestHelper() {}

  public static void progressSurvivesRelog(GameTestHelper helper) {
    ServerPlayer player = GameTestHelpers.mockConnectedServerPlayer(helper);
    PlayerLifecycle.handleJoin(player);
    PlayerStateService.setFact(
        player.getUUID(), FactScope.PLAYER, RELOG_FACT, FactValue.of(true));

    PlayerLifecycle.handleLeave(player);
    GameTestHelpers.assertTrue(
        helper, "State is unloaded on logout", !PlayerStateService.isLoaded(player.getUUID()));

    PlayerLifecycle.handleJoin(player);
    GameTestHelpers.assertEquals(
        helper,
        "Fact is restored from disk",
        Optional.of(FactValue.of(true)),
        PlayerStateService.getFact(player.getUUID(), FactScope.PLAYER, RELOG_FACT));
  }

  public static void traceIsClearedOnLogout(GameTestHelper helper) {
    ServerPlayer player = GameTestHelpers.mockConnectedServerPlayer(helper);
    PlayerLifecycle.handleJoin(player);
    SessionManager.openDialogSession(
        player, new ResourceLocation("dqse_test", "guide"), Optional.empty());
    GameTestHelpers.assertTrue(
        helper,
        "Dialog is traced",
        !ExecutionTraceService.entries(player.getUUID()).isEmpty());

    PlayerLifecycle.handleLeave(player);
    GameTestHelpers.assertTrue(
        helper,
        "Trace is cleared on logout",
        ExecutionTraceService.entries(player.getUUID()).isEmpty());
  }

  public static void blockMarkersFollowThePlayer(GameTestHelper helper) {
    ServerPlayer player = GameTestHelpers.mockConnectedServerPlayer(helper);
    PlayerLifecycle.handleJoin(player);
    BlockPos nearPosition = helper.absolutePos(BlockPos.ZERO);
    BlockPos farPosition = nearPosition.offset(FAR_AWAY_BLOCKS, 0, 0);
    ResourceLocation nearId = new ResourceLocation("test", "marker_near");
    ResourceLocation farId = new ResourceLocation("test", "marker_far");
    MarkerSavedData savedData = MarkerSavedData.get(player.server);
    savedData.register(blockMarker(player, nearId, nearPosition));
    savedData.register(blockMarker(player, farId, farPosition));
    CapturingNetworkTestHandler network = CapturingNetworkTestHandler.install();
    try {
      player.setPos(nearPosition.getX(), nearPosition.getY(), nearPosition.getZ());
      MarkerSync.sendInitial(player);
      List<ResourceLocation> initialIds = markerIds(network.last(MarkerSyncPacket.class));
      GameTestHelpers.assertTrue(helper, "Near marker is sent", initialIds.contains(nearId));
      GameTestHelpers.assertTrue(helper, "Far marker is not sent", !initialIds.contains(farId));

      network.clear();
      MarkerSync.sendChanges(player);
      GameTestHelpers.assertTrue(
          helper, "Nothing is sent without a change", !network.has(MarkerSyncPacket.class));

      player.setPos(farPosition.getX(), farPosition.getY(), farPosition.getZ());
      MarkerSync.sendChanges(player);
      MarkerSyncPacket delta = network.last(MarkerSyncPacket.class);
      GameTestHelpers.assertTrue(
          helper, "Far marker is added after moving", markerIds(delta).contains(farId));
      GameTestHelpers.assertTrue(
          helper, "Near marker is removed after moving", delta.removedMarkerIds().contains(nearId));
    } finally {
      network.restore();
      savedData.remove(nearId);
      savedData.remove(farId);
      PlayerLifecycle.handleLeave(player);
    }
  }

  public static void markersFollowTimeWeatherAndLevel(GameTestHelper helper) {
    ServerPlayer player = GameTestHelpers.mockConnectedServerPlayer(helper);
    PlayerLifecycle.handleJoin(player);
    ServerLevel level = helper.getLevel();
    long previousDayTime = level.getDayTime();
    float previousRainLevel = level.getRainLevel(1);
    ResourceLocation nightId = new ResourceLocation("test", "marker_night");
    ResourceLocation rainId = new ResourceLocation("test", "marker_rain");
    ResourceLocation levelId = new ResourceLocation("test", "marker_level");
    BlockPos position = helper.absolutePos(BlockPos.ZERO);
    MarkerSavedData savedData = MarkerSavedData.get(player.server);
    savedData.register(
        blockMarker(
            player, nightId, position, new TimeOfDayCondition(NIGHT_START, NIGHT_END)));
    savedData.register(
        blockMarker(player, rainId, position, new WeatherCondition(WeatherState.RAIN)));
    savedData.register(
        blockMarker(
            player,
            levelId,
            position,
            new ExperienceLevelCondition(REQUIRED_LEVEL, Integer.MAX_VALUE)));
    CapturingNetworkTestHandler network = CapturingNetworkTestHandler.install();
    try {
      player.setPos(position.getX(), position.getY(), position.getZ());
      level.setDayTime(NOON);
      level.setRainLevel(0);
      MarkerSync.sendChanges(player);
      network.clear();
      MarkerSync.sendChanges(player);
      GameTestHelpers.assertTrue(
          helper, "Nothing is sent while the world stays", !network.has(MarkerSyncPacket.class));

      level.setDayTime(NIGHT_START);
      assertMarkersAdded(helper, player, network, nightId);
      level.setRainLevel(1);
      assertMarkersAdded(helper, player, network, rainId);
      player.experienceLevel = REQUIRED_LEVEL;
      assertMarkersAdded(helper, player, network, levelId);

      level.setDayTime(NOON);
      MarkerSync.sendChanges(player);
      GameTestHelpers.assertEquals(
          helper,
          "Only the night marker is removed at noon",
          List.of(nightId),
          List.copyOf(network.last(MarkerSyncPacket.class).removedMarkerIds()));
    } finally {
      network.restore();
      level.setDayTime(previousDayTime);
      level.setRainLevel(previousRainLevel);
      savedData.remove(nightId);
      savedData.remove(rainId);
      savedData.remove(levelId);
      PlayerLifecycle.handleLeave(player);
    }
  }

  private static void assertMarkersAdded(
      GameTestHelper helper,
      ServerPlayer player,
      CapturingNetworkTestHandler network,
      ResourceLocation markerId) {
    network.clear();
    MarkerSync.sendChanges(player);
    GameTestHelpers.assertEquals(
        helper,
        "Only the marker of the changed condition is sent",
        List.of(markerId),
        markerIds(network.last(MarkerSyncPacket.class)));
  }

  public static void editorReceivesServerContent(GameTestHelper helper) {
    ServerPlayer player = GameTestHelpers.mockConnectedServerPlayer(helper);
    CapturingNetworkTestHandler network = CapturingNetworkTestHandler.install();
    try {
      EditorContentSync.send(player);

      List<ResourceLocation> questIds =
          network.captured().stream()
              .filter(EditorContentMessage.class::isInstance)
              .map(EditorContentMessage.class::cast)
              .flatMap(message -> message.quests().stream())
              .map(QuestSummary::id)
              .toList();
      GameTestHelpers.assertTrue(helper, "Bundled quests are listed", !questIds.isEmpty());
      GameTestHelpers.assertEquals(
          helper, "Every loaded quest is listed", QuestContentRegistry.size(), questIds.size());
    } finally {
      network.restore();
    }
  }

  private static List<ResourceLocation> markerIds(MarkerSyncPacket packet) {
    return packet.changedMarkers().stream().map(ClientMarker::id).toList();
  }

  private static MarkerDefinition blockMarker(
      ServerPlayer player, ResourceLocation id, BlockPos blockPos, Condition... conditions) {
    return new MarkerDefinition(
        id,
        1,
        new ResourceLocation("minecraft", "chest"),
        new MarkerTarget.BlockTarget(player.level().dimension().location(), blockPos),
        MarkerAppearance.DEFAULT,
        Optional.empty(),
        new ConditionGroup(GroupOperator.ALL, List.of(conditions)),
        MarkerSource.COMMAND);
  }
}
