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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.client.screen.ScreenType;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataSet;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionEvents;
import de.markusbordihn.dialogqueststoryengine.network.C2SRateLimiter;
import de.markusbordihn.dialogqueststoryengine.network.message.InteractionScreenDataMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.OpenInteractionScreenMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.OpenOverviewScreenMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.RemoveInteractionMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SaveInteractionMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SyncInteractionDataMessage;
import de.markusbordihn.dialogqueststoryengine.utils.BlockUUID;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public final class InteractionBindingGameTestHelper {

  private static final BlockPos TARGET_BLOCK = new BlockPos(1, 1, 1);
  private static final String STEP_MESSAGE = "You stepped on it.";

  private InteractionBindingGameTestHelper() {}

  public static void testBindAndUnbindBlock(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      InteractionSavedData data = InteractionSavedData.get(environment.server());
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      UUID targetId = BlockUUID.fromBlockPos(helper.getLevel().dimension(), blockPos);

      environment.assertEquals(
          "Unknown type fails", 0, player.runCommand("dqse bind does_not_exist Gate"));

      player.runCommand("dqse bind right_click Old gate");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      player.runCommand("dqse bind step_on Pressure");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertEquals(
          "Label is stored",
          "Old gate",
          data.getInteraction(targetId, InteractionEventType.ON_BLOCK_INTERACT).label());
      environment.assertTrue(
          "Step trigger is stored", data.hasInteraction(targetId, InteractionEventType.ON_STEP_ON));

      player.runCommand("dqse unbind step_on");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "Only the step trigger is removed",
          data.hasInteraction(targetId, InteractionEventType.ON_BLOCK_INTERACT)
              && !data.hasInteraction(targetId, InteractionEventType.ON_STEP_ON));

      player.runCommand("dqse unbind");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "All triggers are removed", data.getInteractionsForTarget(targetId).isEmpty());
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertEquals("Bind mode ended after one click", 0, data.size());
    }
  }

  public static void testBindAndUnbindEntity(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      InteractionSavedData data = InteractionSavedData.get(environment.server());
      Pig pig = helper.spawn(EntityType.PIG, TARGET_BLOCK);

      player.runCommand("dqse bind right_click Pig");
      InteractionEvents.handleRightClickEntity(player, pig);
      environment.assertTrue(
          "Entity is bound",
          data.hasInteraction(pig.getUUID(), InteractionEventType.ON_ENTITY_INTERACT));

      player.runCommand("dqse unbind");
      InteractionEvents.handleRightClickEntity(player, pig);
      environment.assertEquals("Entity is unbound", 0, data.size());
    }
  }

  public static void testStepOnFiresOncePerStep(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      registerMessage(environment, helper, blockPos, InteractionType.STEP_ON, false);

      moveTo(player, blockPos.east().above());
      environment.assertEquals("Nothing beside the block", List.of(), player.messages());
      moveTo(player, blockPos.above());
      environment.assertEquals("Fires on entry", List.of(STEP_MESSAGE), player.messages());
      InteractionEvents.handlePlayerTick(player);
      environment.assertEquals("Standing still is quiet", 1, player.messages().size());
      moveTo(player, blockPos.east().above());
      moveTo(player, blockPos.above());
      environment.assertEquals("Fires again on return", 2, player.messages().size());
      InteractionEvents.handlePlayerLeave(player);
    }
  }

  public static void testCancelDefaultIsReported(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      registerMessage(environment, helper, blockPos, InteractionType.RIGHT_CLICK, false);
      environment.assertTrue(
          "Vanilla action goes on",
          !InteractionEvents.handleRightClickBlock(
              environment.player(), blockPos, helper.getLevel()));
      registerMessage(environment, helper, blockPos, InteractionType.RIGHT_CLICK, true);
      environment.assertTrue(
          "Vanilla action is cancelled",
          InteractionEvents.handleRightClickBlock(
              environment.player(), blockPos, helper.getLevel()));
    }
  }

  public static void testBindingsSurviveSaveAndLoad(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      InteractionEntry entry =
          registerMessage(environment, helper, blockPos, InteractionType.RIGHT_CLICK, true);
      InteractionSavedData reloaded =
          new InteractionSavedData(
              InteractionSavedData.get(environment.server()).save(new CompoundTag()));
      InteractionEntry reloadedEntry =
          reloaded.getInteraction(entry.targetId(), InteractionEventType.ON_BLOCK_INTERACT);
      environment.assertEquals("Entry is unchanged", entry.save(), reloadedEntry.save());
    }
  }

  public static void testEditorPacketsNeedPermission(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      InteractionSavedData data = InteractionSavedData.get(environment.server());
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      InteractionEntry entry =
          createEntry(helper, blockPos, InteractionType.RIGHT_CLICK, false);

      save(player, entry.eventType(), entry);
      environment.assertEquals("Players cannot save", 0, data.size());
      player.setPermissionLevel(2);
      save(player, entry.eventType(), entry);
      environment.assertEquals("Operators can save", 1, data.size());

      open(player, entry);
      environment.assertEquals(
          "Editor gets the saved entry",
          entry.label(),
          environment.lastPacket(InteractionScreenDataMessage.class).entry().label());

      InteractionEntry stepEntry = entry.withEdits(InteractionType.STEP_ON, "Moved");
      save(player, entry.eventType(), stepEntry);
      environment.assertEquals("Changing the type keeps one entry", 1, data.size());
      environment.assertTrue(
          "Entry moved to the new event",
          data.hasInteraction(entry.targetId(), InteractionEventType.ON_STEP_ON));

      player.setPermissionLevel(0);
      environment.network().clear();
      open(player, stepEntry);
      remove(player, stepEntry);
      environment.assertTrue(
          "Players cannot open the editor", environment.network().captured().isEmpty());
      environment.assertEquals("Players cannot remove", 1, data.size());
      player.setPermissionLevel(2);
      remove(player, stepEntry);
      environment.assertEquals("Operators can remove", 0, data.size());
    }
  }

  public static void testUsedTypesAreNeverOverwritten(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      InteractionSavedData data = InteractionSavedData.get(environment.server());
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      InteractionEntry entry =
          registerMessage(environment, helper, blockPos, InteractionType.RIGHT_CLICK, false);
      player.setPermissionLevel(2);

      saveNew(player, entry.withEdits(InteractionType.STEP_ON, "Plate"));
      environment.assertEquals("A new entry removes nothing", 2, data.size());
      environment.assertEquals(
          "The editor gets the new list",
          2,
          environment.lastPacket(SyncInteractionDataMessage.class).entries().size());

      saveNew(player, entry.withEdits(InteractionType.RIGHT_CLICK, "Second"));
      environment.assertTrue(
          "The refusal is reported", player.hasMessage("'Second' was not saved"));
      player.runCommand("dqse bind right_click Third");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "Binding names the existing trigger",
          player.hasMessage("already has the on_block_interact trigger 'Test'"));
      player.runCommand("dqse bind open_holopad Fourth");
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "Binding refuses types that never fire", player.hasMessage("does not work on"));
      environment.assertEquals("Nothing was added", 2, data.size());
      environment.assertEquals(
          "The first entry is unchanged",
          entry.save(),
          data.getInteraction(entry.targetId(), entry.eventType()).save());
    }
  }

  public static void testWandInTheAirOpensTheMenu(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      Item wand =
          BuiltInRegistries.ITEM.get(
              new ResourceLocation(Constants.MOD_ID, Constants.INTERACTION_WAND));
      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wand));

      wand.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
      environment.assertTrue(
          "Players get no menu", !environment.network().has(OpenOverviewScreenMessage.class));

      player.setPermissionLevel(2);
      wand.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
      environment.assertEquals(
          "Operators get the main menu",
          ScreenType.MAIN,
          environment.lastPacket(OpenOverviewScreenMessage.class).screenType());
    }
  }

  public static void testEditorPacketsAreRateLimited(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      InteractionSavedData data = InteractionSavedData.get(environment.server());
      InteractionEntry entry =
          createEntry(
              helper, helper.absolutePos(TARGET_BLOCK), InteractionType.RIGHT_CLICK, false);
      player.setPermissionLevel(2);
      data.register(entry);
      while (C2SRateLimiter.allow(player.getUUID())) {}

      open(player, entry);
      environment.assertTrue(
          "Opening is dropped", environment.network().captured().isEmpty());
      remove(player, entry);
      environment.assertEquals("Removing is dropped", 1, data.size());
      save(player, entry.eventType(), entry.withEdits(InteractionType.RIGHT_CLICK, "Changed"));
      environment.assertEquals(
          "Saving is dropped",
          entry.label(),
          data.getInteraction(entry.targetId(), entry.eventType()).label());
      C2SRateLimiter.clear(player.getUUID());
    }
  }

  private static void save(
      RecordingServerPlayer player,
      InteractionEventType previousEventType,
      InteractionEntry entry) {
    UiActionTestDriver.receiveOnServer(
        player,
        new SaveInteractionMessage(Optional.of(previousEventType), entry),
        SaveInteractionMessage::create);
  }

  private static void saveNew(RecordingServerPlayer player, InteractionEntry entry) {
    UiActionTestDriver.receiveOnServer(
        player,
        new SaveInteractionMessage(Optional.empty(), entry),
        SaveInteractionMessage::create);
  }

  private static void open(RecordingServerPlayer player, InteractionEntry entry) {
    UiActionTestDriver.receiveOnServer(
        player,
        new OpenInteractionScreenMessage(entry.targetId(), entry.eventType()),
        OpenInteractionScreenMessage::create);
  }

  private static void remove(RecordingServerPlayer player, InteractionEntry entry) {
    UiActionTestDriver.receiveOnServer(
        player, new RemoveInteractionMessage(entry), RemoveInteractionMessage::create);
  }

  private static InteractionEntry registerMessage(
      GameTestEnvironment environment,
      GameTestHelper helper,
      BlockPos blockPos,
      InteractionType interactionType,
      boolean cancelDefaultAction) {
    InteractionEntry entry = createEntry(helper, blockPos, interactionType, cancelDefaultAction);
    InteractionSavedData.get(environment.server()).register(entry);
    return entry;
  }

  private static InteractionEntry createEntry(
      GameTestHelper helper,
      BlockPos blockPos,
      InteractionType interactionType,
      boolean cancelDefaultAction) {
    ActionDataSet actionDataSet = new ActionDataSet();
    actionDataSet.add(ActionDataEntry.sendMessage(STEP_MESSAGE, ""));
    return InteractionEntry.forBlockInteract(
            BlockUUID.fromBlockPos(helper.getLevel().dimension(), blockPos),
            blockPos,
            TargetKind.BLOCK,
            interactionType,
            "Test",
            helper.getLevel().dimension().location())
        .withEdits(interactionType, "Test", actionDataSet, cancelDefaultAction);
  }

  private static void moveTo(RecordingServerPlayer player, BlockPos blockPos) {
    player.moveTo(blockPos, 0.0f, 0.0f);
    InteractionEvents.handlePlayerTick(player);
  }
}
