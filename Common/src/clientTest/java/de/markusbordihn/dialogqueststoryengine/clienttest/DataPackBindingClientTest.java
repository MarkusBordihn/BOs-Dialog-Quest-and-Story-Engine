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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.EntitySpawn;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.TestArea;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DataPackBindingClientTest extends ClientTestBase {

  private static final int BLOCK_PLATFORM_X = 60;
  private static final int BLOCK_TARGET_Z = 3;
  private static final int ENTITY_PLATFORM_X = 80;
  private static final int KILL_PLATFORM_X = 100;
  private static final double ENTITY_Z = 3.5;
  private static final long CLICK_SETTLE_TICKS = 30;
  private static final UUID MESSAGE_ENTITY_ID =
      UUID.fromString("00000000-0000-4000-8000-0000000000d1");
  private static final UUID DIALOG_ENTITY_ID =
      UUID.fromString("00000000-0000-4000-8000-0000000000d2");

  private static void summonBoundCow(UUID entityId, String uuidIntArray) {
    String command =
        "summon minecraft:cow "
            + (ENTITY_PLATFORM_X + 0.5)
            + " "
            + STANDING_Y
            + " "
            + ENTITY_Z
            + " {UUID:"
            + uuidIntArray
            + ",NoAI:1b}";
    assertTrue(client.runCommandSilently(command).result() > 0, command);
    client.lookAtEntity(entityId);
  }

  @Test
  @DisplayName("Data pack block binding fires when the bound block is right-clicked")
  void dataPackBlockBindingFires() {
    standOnPlatform(BLOCK_PLATFORM_X, 0, 0.0f, 0.0f);
    client.fill(
        TestArea.block(BLOCK_PLATFORM_X, STANDING_Y, BLOCK_TARGET_Z), "minecraft:stone_bricks");
    enableTestMode();

    awaitChatLine(
        () -> client.useOnBlock(BLOCK_PLATFORM_X, STANDING_Y, BLOCK_TARGET_Z),
        "The bound block answers.");
  }

  @Test
  @DisplayName("Entity interaction runs exactly once per right-click")
  void entityInteractionRunsOncePerClick() {
    standOnPlatform(ENTITY_PLATFORM_X, 0, 0.0f, 0.0f);
    enableTestMode();
    summonBoundCow(MESSAGE_ENTITY_ID, "[I;0,16384,-2147483648,209]");

    long executions =
        countChatLines(client::useHeldItem, "The bound entity answers.", CLICK_SETTLE_TICKS);

    assertEquals(1, executions, "The entity interaction did not run exactly once per click");
  }

  @Test
  @DisplayName("Entity-bound data pack open_dialog interaction opens the dialog screen")
  void entityBoundOpenDialogOpensScreen() {
    standOnPlatform(ENTITY_PLATFORM_X, 0, 0.0f, 0.0f);
    enableTestMode();
    summonBoundCow(DIALOG_ENTITY_ID, "[I;0,16384,-2147483648,210]");

    client.useHeldItem();

    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS), Until.widgetPresent(By.text("Goodbye")));
  }

  @Test
  @DisplayName("Melee kill completes the chicken hunt quest")
  void meleeKillCompletesKillQuest() {
    standOnPlatform(KILL_PLATFORM_X, 0, 0.0f, 0.0f);
    client.clearInventory();
    client.equip("minecraft:iron_sword");
    UUID chicken =
        client.spawnEntity(
            EntitySpawn.of("minecraft:chicken", KILL_PLATFORM_X + 0.5, STANDING_Y, ENTITY_Z)
                .withNoAi(true));
    awaitChatLine(
        () -> runModCommand("dqse quest start dqse_test:kill_quest"),
        "Quest started: dqse_test:kill_quest");

    awaitChatLine(() -> client.attackEntity(chicken), "Quest complete: dqse_test:kill_quest");
  }

  @AfterEach
  void removeBoundEntitiesAndEmptyInventory() {
    client.runCommandSilently("kill " + MESSAGE_ENTITY_ID);
    client.runCommandSilently("kill " + DIALOG_ENTITY_ID);
    client.clearInventory();
  }
}
