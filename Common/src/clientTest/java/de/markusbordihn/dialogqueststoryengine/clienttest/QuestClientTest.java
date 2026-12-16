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
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.CaptureComparison;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Position;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuestClientTest extends ClientTestBase {

  private static final String EMERALD = "minecraft:emerald";
  private static final float LOOK_UP = -90.0f;
  private static final float LOOK_DOWN = 90.0f;
  private static final long TITLE_FADE_IN_TICKS = 15;
  private static final long TITLE_GONE_TICKS = 100;
  private static final long MINIMUM_TITLE_PIXELS = 400;

  private static void dropItemsAtPlayer(String item, int count) {
    Position playerPosition = client.playerPosition();
    client.spawnEntity(
        EntitySpawn.of("minecraft:item", playerPosition.x(), playerPosition.y(), playerPosition.z())
            .withNbt("{Item:{id:\"" + item + "\",Count:" + count + "b},PickupDelay:0s}"));
  }

  private static String questState(String questId) {
    return runModCommand("dqse quest state " + questId).feedback();
  }

  private static void useHeldItemAndAwaitDialog(String item, String choiceLabel) {
    client.equip(item);
    client.useHeldItem();
    client.await(
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS), Until.widgetPresent(By.text(choiceLabel)));
  }

  @Test
  @DisplayName("Paper delivery: dialog start, real item pickup and dialog turn-in pay the reward")
  void paperDeliveryQuestCompletesThroughDialogAndPickup() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    client.clearInventory();
    openGuideDialog();

    awaitChatLine(
        () -> clickDialogChoice("[quest] Start the paper delivery quest"),
        "Quest started: dqse_test:delivery_quest");
    client.await(Until.widgetPresent(By.text("On my way")));
    clickDialogChoice("On my way");
    client.await(Until.noScreen());
    String startedState = questState("dqse_test:delivery_quest");
    assertTrue(startedState.contains("ACTIVE"), startedState);
    assertTrue(startedState.contains("collect=ACTIVE 0/3"), startedState);
    assertTrue(startedState.contains("turn_in=LOCKED"), startedState);

    awaitChatLine(() -> dropItemsAtPlayer("minecraft:paper", 3), "✔ collect");
    client.await(Until.itemCount("minecraft:paper", 3));
    String collectedState = questState("dqse_test:delivery_quest");
    assertTrue(collectedState.contains("collect=COMPLETED 3/3"), collectedState);
    assertTrue(collectedState.contains("turn_in=ACTIVE"), collectedState);

    openGuideDialog();
    awaitChatLine(
        () -> clickDialogChoice("[turn-in] Here are your 3 papers"),
        "Quest complete: dqse_test:delivery_quest");
    client.await(Until.widgetPresent(By.text("Thanks")), Until.itemCount(EMERALD, 2));
    client.saveScreenshot("delivery_thanks");
    clickDialogChoice("Thanks");
    client.await(Until.noScreen());
  }

  @Test
  @DisplayName("Courier chain advances at a second dialog and finishes with a pickup turn-in")
  void courierChainCompletesAcrossTwoDialogs() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    client.clearInventory();
    enableTestMode();
    openGuideDialog();
    awaitChatLine(
        () -> clickDialogChoice("[chain] Start the courier chain"),
        "Quest started: dqse_test:chain_intro");
    client.await(Until.widgetPresent(By.text("Will do")));
    clickDialogChoice("Will do");
    client.await(Until.noScreen());

    useHeldItemAndAwaitDialog("minecraft:book", "[chain 1/2] The guide sends greetings");
    awaitChatLine(
        () -> clickDialogChoice("[chain 1/2] The guide sends greetings"),
        "Quest complete: dqse_test:chain_intro");
    client.await(Until.widgetPresent(By.text("Got it")));
    clickDialogChoice("Got it");
    client.await(Until.noScreen());

    useHeldItemAndAwaitDialog("minecraft:book", "[chain 2/2] Any work for me?");
    awaitChatLine(
        () -> clickDialogChoice("[chain 2/2] Any work for me?"),
        "Quest started: dqse_test:chain_finale");
    client.await(Until.widgetPresent(By.text("On my way")));
    clickDialogChoice("On my way");
    client.await(Until.noScreen());

    dropItemsAtPlayer("minecraft:feather", 2);
    client.await(Until.itemCount("minecraft:feather", 2));
    useHeldItemAndAwaitDialog("minecraft:book", "[chain turn-in] Here are your 2 feathers");
    awaitChatLine(
        () -> clickDialogChoice("[chain turn-in] Here are your 2 feathers"),
        "Quest complete: dqse_test:chain_finale");
    client.await(Until.widgetPresent(By.text("Thanks")), Until.itemCount(EMERALD, 3));
    clickDialogChoice("Thanks");
    client.await(Until.noScreen());
  }

  @Test
  @DisplayName("Location step completes on arrival and shows the completion title")
  void locationStepCompletesOnArrivalWithTitle() {
    client.fill(TestArea.block(0, 63, 0), "minecraft:smooth_stone");
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_DOWN);
    awaitChatLine(
        () -> runModCommand("dqse quest start dqse_example:explorer_quest"),
        "Quest started: dqse_example:explorer_quest");

    awaitChatLine(
        () -> client.teleport(0.5, 64, 0.5, 0.0f, LOOK_DOWN),
        "Quest complete: dqse_example:explorer_quest");
    client.await(Until.ticksElapsed(TITLE_FADE_IN_TICKS));
    String titleFrame = client.retainFrame();
    client.saveScreenshot("explorer_title");
    client.await(Until.ticksElapsed(TITLE_GONE_TICKS));

    CaptureComparison titleChanges = changesInTitleBandSince(titleFrame);
    assertTrue(
        titleChanges.changedPixels() >= MINIMUM_TITLE_PIXELS,
        "No completion title was drawn: " + titleChanges);
  }

  @Test
  @DisplayName("Quest progress and paid rewards survive a relog without a second payout")
  void questStateSurvivesRelogWithoutSecondReward() {
    standOnPlatform(OUTSIDE_TEST_AREA_X, 0, 0.0f, LOOK_UP);
    client.clearInventory();
    runModCommand("dqse quest start dqse_example:hunt_quest");

    client.reopenWorld();
    String activeState = questState("dqse_example:hunt_quest");
    assertTrue(activeState.contains("-> ACTIVE"), activeState);

    runModCommand("dqse quest complete dqse_example:hunt_quest");
    client.await(Until.itemCount(EMERALD, 1));
    client.reopenWorld();
    client.await(Until.ticksElapsed(40));
    String completedState = questState("dqse_example:hunt_quest");
    assertTrue(completedState.contains("-> COMPLETED"), completedState);

    client.runCommandSilently("dqse quest complete dqse_example:hunt_quest");
    client.await(Until.ticksElapsed(20));
    assertEquals(1, client.itemCount(EMERALD), "The completed quest paid its reward twice");
  }

  @AfterEach
  void emptyInventory() {
    client.clearInventory();
  }
}
