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

import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataSet;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.interaction.ActionDataExecutor;
import de.markusbordihn.dialogqueststoryengine.interaction.ActionDiagnostics;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.RunCommandAction;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.OpenStorySessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.story.OpenClientStoryPacket;
import de.markusbordihn.dialogqueststoryengine.utils.BlockUUID;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Items;

public final class WandActionGameTestHelper {

  private static final ResourceLocation DELIVERY_QUEST = testContent("delivery_quest");
  private static final ResourceLocation KILL_QUEST = testContent("kill_quest");
  private static final ResourceLocation CHAIN_QUEST = testContent("chain_intro");
  private static final ResourceLocation GUIDE_DIALOG = testContent("guide");
  private static final ResourceLocation MISSING_DIALOG = testContent("does_not_exist");
  private static final ResourceLocation GUIDE_STORY = testContent("guide_story");
  private static final ResourceLocation TEST_FUNCTION = testContent("mark_executed");
  private static final ResourceLocation FUNCTION_STORAGE = testContent("function");
  private static final ResourceLocation DISPLAY_STORY =
      new ResourceLocation("dqse_example", "builtin_intro");
  private static final String TEST_FACT = "dqse_test.wand_fact";
  private static final String COMMAND_TAG = "dqse_test_command";
  private static final String TAG_COMMAND = "tag {player_uuid} add " + COMMAND_TAG;

  private WandActionGameTestHelper() {}

  public static void testQuestActions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      execute(environment, ActionDataEntry.startQuest(DELIVERY_QUEST));
      assertQuestState(environment, DELIVERY_QUEST, QuestState.ACTIVE);
      execute(environment, ActionDataEntry.failQuest(DELIVERY_QUEST));
      assertQuestState(environment, DELIVERY_QUEST, QuestState.FAILED);

      execute(environment, ActionDataEntry.startQuest(KILL_QUEST));
      execute(environment, ActionDataEntry.advanceQuestStep(KILL_QUEST, "hunt"));
      assertQuestState(environment, KILL_QUEST, QuestState.COMPLETED);

      execute(environment, ActionDataEntry.startQuest(CHAIN_QUEST));
      execute(environment, ActionDataEntry.completeQuest(CHAIN_QUEST));
      assertQuestState(environment, CHAIN_QUEST, QuestState.COMPLETED);
    }
  }

  public static void testStoryAndFactActions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      execute(environment, ActionDataEntry.unlockStory(DISPLAY_STORY));
      environment.assertTrue(
          "Story is unlocked", environment.playerState().stories().isUnlocked(DISPLAY_STORY));
      environment.assertTrue(
          "Story is not read yet", !environment.playerState().stories().isRead(DISPLAY_STORY));
      execute(environment, ActionDataEntry.markStoryRead(DISPLAY_STORY));
      environment.assertTrue(
          "Story is read", environment.playerState().stories().isRead(DISPLAY_STORY));

      execute(environment, ActionDataEntry.setFact(TEST_FACT, "true"));
      environment.assertEquals(
          "Fact keeps its type and key",
          Optional.of(FactValue.of(true)),
          environment.fact(TEST_FACT));
      execute(environment, ActionDataEntry.removeFact(TEST_FACT));
      environment.assertTrue("Fact is removed", environment.fact(TEST_FACT).isEmpty());
    }
  }

  public static void testOpenActions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      ResourceLocation themeId = new ResourceLocation("dqse_example", "builtin_holopad");
      execute(environment, ActionDataEntry.openStory(DISPLAY_STORY, themeId));
      environment.assertEquals(
          "Story opens with its theme",
          new OpenClientStoryPacket(DISPLAY_STORY, themeId),
          environment.lastPacket(OpenClientStoryPacket.class));

      execute(environment, ActionDataEntry.openInteractiveStory(GUIDE_STORY));
      environment.assertEquals(
          "Interactive story opens",
          GUIDE_STORY,
          environment.lastPacket(OpenStorySessionPacket.class).storyId());

      execute(environment, ActionDataEntry.openDialog(GUIDE_DIALOG));
      environment.assertEquals(
          "Dialog opens",
          GUIDE_DIALOG,
          environment.lastPacket(DialogSessionPacket.class).dialogId());
    }
  }

  public static void testMissingContentIsReported(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      BlockPos blockPos = helper.absolutePos(new BlockPos(1, 1, 1));
      UUID targetId = BlockUUID.fromBlockPos(helper.getLevel().dimension(), blockPos);
      RecordingServerPlayer player = environment.player();
      ActionDataEntry openMissingDialog = ActionDataEntry.openDialog(MISSING_DIALOG);
      String issue = "OPEN_DIALOG: dialog not found: " + MISSING_DIALOG;

      executeOn(environment, targetId, openMissingDialog);
      environment.assertEquals("Players are not told", List.of(), player.messages());

      player.setPermissionLevel(2);
      executeOn(environment, targetId, openMissingDialog);
      environment.assertEquals("Operators are told", List.of("⚠ " + issue), player.messages());

      ActionDiagnostics.clear(targetId);
      InteractionEntry interaction =
          InteractionEntry.createTemplate(
              targetId, TargetKind.BLOCK, blockPos, helper.getLevel().dimension().location());
      interaction.actionDataSet().add(openMissingDialog);
      environment.assertEquals(
          "The editor lists it without a click",
          List.of(issue),
          ActionDiagnostics.formatWithMissingContent(targetId, List.of(interaction)));

      player.messages().clear();
      new OpenDialogAction(MISSING_DIALOG)
          .execute(
              new ActionContext(
                  player,
                  environment.playerState(),
                  environment.server(),
                  "missing-dialog-test",
                  Optional.empty()));
      environment.assertEquals(
          "Data pack actions tell operators",
          List.of("⚠ Dialog not found: " + MISSING_DIALOG),
          player.messages());
    }
  }

  public static void testGiveActions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      execute(
          environment,
          ActionDataEntry.giveItem(new ResourceLocation("minecraft", "emerald"), 3),
          ActionDataEntry.giveExperience(20));
      environment.assertEquals(
          "Items arrive", 3, environment.player().getInventory().countItem(Items.EMERALD));
      environment.assertEquals(
          "Experience arrives", 20, environment.player().totalExperience);
    }
  }

  public static void testMessageSpeaker(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
      pig.setCustomName(Component.literal("Berta"));
      RecordingServerPlayer player = environment.player();
      String playerName = player.getName().getString();

      executeOn(environment, pig.getUUID(), ActionDataEntry.sendMessage("Oink", "@entity"));
      environment.assertTrue("Entity speaks", player.hasMessage("<Berta> Oink"));

      execute(environment, ActionDataEntry.sendMessage("Hello {player}", "Guard"));
      environment.assertTrue(
          "Named speaker and placeholder", player.hasMessage("<Guard> Hello " + playerName));

      player.messages().clear();
      execute(environment, ActionDataEntry.sendMessage("Forged", playerName));
      environment.assertEquals(
          "Players cannot be impersonated", List.of("Forged"), player.messages());
    }
  }

  public static void testHighestPriorityRunsFirst(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      execute(
          environment,
          ActionDataEntry.sendMessage("second", "").withConditionAndPriority("", 1),
          ActionDataEntry.sendMessage("third", "").withConditionAndPriority("", -5),
          ActionDataEntry.sendMessage("first", "").withConditionAndPriority("", 10));
      environment.assertEquals(
          "Execution order",
          List.of("first", "second", "third"),
          environment.player().messages());
    }
  }

  public static void testConditionsGateActions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      UUID targetId = UUID.randomUUID();
      String condition =
          "{\"type\": \"dqse:fact_equals\", \"scope\": \"player\", \"fact\": \""
              + TEST_FACT
              + "\", \"value\": true}";
      ActionDataEntry gated =
          ActionDataEntry.sendMessage("gated", "").withConditionAndPriority(condition, 0);
      ActionDataEntry broken =
          ActionDataEntry.sendMessage("broken", "").withConditionAndPriority("{\"type\":", 0);

      executeOn(environment, targetId, gated, broken);
      environment.assertEquals("Nothing runs", List.of(), environment.player().messages());
      environment.assertTrue(
          "Broken condition is reported for the editor",
          ActionDiagnostics.formatFor(targetId).stream()
              .anyMatch(line -> line.contains("invalid condition")));

      execute(environment, ActionDataEntry.setFact(TEST_FACT, "true"));
      executeOn(environment, targetId, gated);
      environment.assertEquals(
          "Action runs when the fact matches",
          List.of("gated"),
          environment.player().messages());
      ActionDiagnostics.clear(targetId);
    }
  }

  public static void testCommandActionsFollowSecurityConfig(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      UUID targetId = UUID.randomUUID();
      RecordingServerPlayer player = environment.player();

      executeOn(environment, targetId, ActionDataEntry.runCommand(TAG_COMMAND));
      environment.assertTrue(
          "Disabled by default", !player.getTags().contains(COMMAND_TAG));
      environment.assertTrue(
          "Reason names the config key",
          ActionDiagnostics.formatFor(targetId).stream()
              .anyMatch(line -> line.contains("enable_command_actions")));

      SecurityConfig.configure(true, List.of(), 2);
      executeOn(environment, targetId, ActionDataEntry.runCommand(TAG_COMMAND));
      SecurityConfig.configure(true, List.of("say", "ta"), 2);
      executeOn(environment, targetId, ActionDataEntry.runCommand(TAG_COMMAND));
      environment.assertTrue(
          "Commands outside the whitelist do not run", !player.getTags().contains(COMMAND_TAG));

      SecurityConfig.configure(true, List.of("tag"), 0);
      executeOn(environment, targetId, ActionDataEntry.runCommand(TAG_COMMAND));
      environment.assertTrue(
          "The configured permission level applies", !player.getTags().contains(COMMAND_TAG));

      SecurityConfig.configure(true, List.of("tag"), 2);
      executeOn(environment, targetId, ActionDataEntry.runCommand("/" + TAG_COMMAND));
      environment.assertTrue(
          "Whitelisted command runs", player.getTags().contains(COMMAND_TAG));
      ActionDiagnostics.clear(targetId);
    }
  }

  public static void testDataPackCommandActionFollowsSecurityConfig(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      ActionContext actionContext =
          new ActionContext(
              environment.player(),
              environment.playerState(),
              environment.server(),
              "security-test",
              Optional.empty());
      RunCommandAction action = new RunCommandAction(TAG_COMMAND, 2);

      action.execute(actionContext);
      SecurityConfig.configure(true, List.of("say"), 2);
      action.execute(actionContext);
      environment.assertTrue(
          "Blocked while not allowed", !environment.player().getTags().contains(COMMAND_TAG));

      SecurityConfig.configure(true, List.of("*"), 2);
      action.execute(actionContext);
      environment.assertTrue(
          "Runs when allowed", environment.player().getTags().contains(COMMAND_TAG));
    }
  }

  public static void testFunctionActionFollowsSecurityConfig(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      environment.server().getCommandStorage().set(FUNCTION_STORAGE, new CompoundTag());
      execute(environment, ActionDataEntry.runFunction(TEST_FUNCTION));
      environment.assertTrue("Disabled by default", !functionExecuted(environment));

      SecurityConfig.configure(true, List.of(), 2);
      execute(environment, ActionDataEntry.runFunction(TEST_FUNCTION));
      environment.assertTrue("Runs when enabled", functionExecuted(environment));
    }
  }

  private static boolean functionExecuted(GameTestEnvironment environment) {
    return environment.server().getCommandStorage().get(FUNCTION_STORAGE).getBoolean("executed");
  }

  private static void assertQuestState(
      GameTestEnvironment environment, ResourceLocation questId, QuestState questState) {
    environment.assertEquals(
        "State of " + questId, questState, environment.playerState().getQuest(questId).state());
  }

  private static void execute(GameTestEnvironment environment, ActionDataEntry... actions) {
    executeOn(environment, null, actions);
  }

  private static void executeOn(
      GameTestEnvironment environment, UUID targetId, ActionDataEntry... actions) {
    ActionDataSet actionDataSet = new ActionDataSet();
    for (ActionDataEntry action : actions) {
      actionDataSet.add(action);
    }
    ActionDataExecutor.execute(
        actionDataSet, environment.player(), environment.server(), targetId);
  }

  private static ResourceLocation testContent(String path) {
    return new ResourceLocation("dqse_test", path);
  }
}
