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
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.marker.MarkerSync;
import de.markusbordihn.dialogqueststoryengine.network.message.EditorContentMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.marker.MarkerSyncPacket;
import de.markusbordihn.dialogqueststoryengine.server.EditorContentSync;
import de.markusbordihn.dialogqueststoryengine.server.PlayerLifecycle;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class PlayerSyncGameTestHelper {

  private static final String RELOG_FACT = "test.survives_relog";
  private static final int FAR_AWAY_BLOCKS = 4096;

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
      MarkerSync.markDirty(player.getUUID());
      MarkerSync.handleServerTick(player.server);
      network.clear();
      MarkerSync.handleServerTick(player.server);
      GameTestHelpers.assertTrue(
          helper, "Nothing is sent without a change", !network.has(MarkerSyncPacket.class));

      player.setPos(farPosition.getX(), farPosition.getY(), farPosition.getZ());
      MarkerSync.handleServerTick(player.server);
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
      ServerPlayer player, ResourceLocation id, BlockPos blockPos) {
    return new MarkerDefinition(
        id,
        1,
        new ResourceLocation("minecraft", "chest"),
        new MarkerTarget.BlockTarget(player.level().dimension().location(), blockPos),
        MarkerAppearance.DEFAULT,
        Optional.empty(),
        ConditionGroup.ALWAYS_TRUE,
        MarkerSource.COMMAND);
  }
}
