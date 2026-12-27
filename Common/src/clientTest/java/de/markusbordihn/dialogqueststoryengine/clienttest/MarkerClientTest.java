/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.clienttest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.EntitySpawn;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.TestArea;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MarkerClientTest extends ClientTestBase {

  private static final int MARKER_TARGET_Z = 4;
  private static final TestArea WALL =
      TestArea.between(
          OUTSIDE_TEST_AREA_X - 3,
          STANDING_Y,
          2,
          OUTSIDE_TEST_AREA_X + 3,
          STANDING_Y + 3,
          2);
  private static final long MINIMUM_MARKER_PIXELS = 150;
  private static final long MAXIMUM_LEFTOVER_PIXELS = 40;
  private static final String SET_EMERALD_MARKER =
      "dqse marker set minecraft:emerald 0.6 0.5 \"#35E0D5\"";

  private static void lookAtMarkerTarget() {
    client.teleport(OUTSIDE_TEST_AREA_X + 0.5, STANDING_Y, 0.5, 0.0f, 10.0f);
    client.lookAt(OUTSIDE_TEST_AREA_X, STANDING_Y, MARKER_TARGET_Z);
    client.await(Until.chunksRendered(), Until.ticksElapsed(FRAME_SETTLE_TICKS));
  }

  private static void fillWall(String block) {
    client.fill(WALL, block);
    client.await(Until.chunksRendered(), Until.ticksElapsed(FRAME_SETTLE_TICKS));
  }

  @Test
  @DisplayName("Command marker renders on the looked-at block, survives a relog and clears")
  void commandMarkerRendersPersistsAndClears() {
    buildPlatform(OUTSIDE_TEST_AREA_X, 0);
    client.fill(
        TestArea.block(OUTSIDE_TEST_AREA_X, STANDING_Y, MARKER_TARGET_Z), "minecraft:stone_bricks");
    lookAtMarkerTarget();
    String withoutMarker = client.retainFrame();

    runModCommand(SET_EMERALD_MARKER);

    awaitChangesSince(withoutMarker, ClientTestBase::changesSince, MINIMUM_MARKER_PIXELS);
    client.saveScreenshot("command_marker");
    String listFeedback = runModCommand("dqse marker list").feedback();
    assertTrue(listFeedback.contains("minecraft:emerald"), listFeedback);

    client.reopenWorld();
    lookAtMarkerTarget();
    String afterRelog = client.retainFrame();
    client.saveScreenshot("command_marker_after_relog");
    runModCommand("dqse marker clear");
    awaitChangesSince(afterRelog, ClientTestBase::changesSince, MINIMUM_MARKER_PIXELS);
  }

  @ParameterizedTest(name = "{0}")
  @DisplayName("Block, colored and enchanted items render as markers and stay hidden behind walls")
  @ValueSource(
      strings = {
        "minecraft:dirt",
        "minecraft:leather_chestplate",
        "minecraft:zombie_spawn_egg",
        "minecraft:enchanted_golden_apple"
      })
  void markerVariantsRenderAndAreHiddenBehindWalls(String item) {
    buildPlatform(OUTSIDE_TEST_AREA_X, 0);
    client.fill(
        TestArea.block(OUTSIDE_TEST_AREA_X, STANDING_Y, MARKER_TARGET_Z), "minecraft:stone_bricks");
    lookAtMarkerTarget();
    String withoutMarker = client.retainFrame();
    fillWall("minecraft:stone");
    String wallWithoutMarker = client.retainFrame();
    fillWall("minecraft:air");

    runModCommand("dqse marker set " + item + " 0.6 0.5 \"#35E0D5\"");
    awaitChangesSince(withoutMarker, ClientTestBase::changesSince, MINIMUM_MARKER_PIXELS);
    client.saveScreenshot("marker_" + item.substring(item.indexOf(':') + 1));

    fillWall("minecraft:stone");
    awaitBackToBaseline(wallWithoutMarker, ClientTestBase::changesSince, MAXIMUM_LEFTOVER_PIXELS);
    fillWall("minecraft:air");
    runModCommand("dqse marker clear");
    awaitBackToBaseline(withoutMarker, ClientTestBase::changesSince, MAXIMUM_LEFTOVER_PIXELS);
  }

  @Test
  @DisplayName("Data pack block marker appears with the test mode fact and hides without it")
  void dataPackMarkerFollowsItsFactCondition() {
    client.fill(TestArea.between(-1, 71, 18, 1, 71, 21), "minecraft:smooth_stone");
    client.teleport(0.5, 72, 19.5, 180.0f, 0.0f);
    client.lookAtPoint(0.5, 71.5, 0.5);
    client.await(Until.chunksRendered(), Until.ticksElapsed(FRAME_SETTLE_TICKS));
    String withoutMarker = client.retainFrame();

    enableTestMode();

    awaitChangesSince(withoutMarker, ClientTestBase::changesSince, MINIMUM_MARKER_PIXELS);
    client.saveScreenshot("data_pack_marker");
    disableTestMode();
    awaitBackToBaseline(withoutMarker, ClientTestBase::changesSince, MAXIMUM_LEFTOVER_PIXELS);
  }

  @Test
  @DisplayName("Auto quest markers show above a villager and vanish when the quest completes")
  void autoQuestMarkersFollowTheQuest() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, 0.0f);
    client.clearInventory();
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    String withoutMarkers = client.retainFrame();

    client.spawnEntity(
        EntitySpawn.of(
                "minecraft:villager",
                OUTSIDE_TEST_AREA_X + 0.5,
                STANDING_Y,
                MARKER_TARGET_Z + 0.5)
            .withNoAi(true));
    awaitChangesSince(
        withoutMarkers, ClientTestBase::changesAboveEntitySince, MINIMUM_MARKER_PIXELS);
    client.saveScreenshot("quest_available");
    String availableMarker = client.retainFrame();

    runModCommand("dqse quest start dqse_example:first_quest");

    awaitChangesSince(
        availableMarker, ClientTestBase::changesAboveEntitySince, MINIMUM_MARKER_PIXELS);
    client.saveScreenshot("quest_markers");
    awaitChatLine(client::useHeldItem, "✔ talk_to_villager");
    awaitChatLine(
        () ->
            client.spawnEntity(
                EntitySpawn.of(
                        "minecraft:item", OUTSIDE_TEST_AREA_X + 0.5, STANDING_Y, 0.5)
                    .withNbt("{Item:{id:\"minecraft:oak_log\",Count:5b},PickupDelay:0s}")),
        "Quest complete: dqse_example:first_quest");
    awaitBackToBaseline(
        withoutMarkers, ClientTestBase::changesAboveEntitySince, MAXIMUM_LEFTOVER_PIXELS);
  }

  @AfterEach
  void removeWallAndEmptyInventory() {
    client.fill(WALL, "minecraft:air");
    client.clearInventory();
  }
}
