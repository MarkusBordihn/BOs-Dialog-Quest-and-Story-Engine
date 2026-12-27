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

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.tree.CommandNode;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionDefinitionExecutor;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionEvents;
import de.markusbordihn.dialogqueststoryengine.network.message.OpenOverviewScreenMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SyncInteractionDataMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.OpenStorySessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDeltaPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.story.OpenClientStoryPacket;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgressSync;
import de.markusbordihn.dialogqueststoryengine.utils.BlockUUID;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class CommandGameTestHelper {

  private static final ResourceLocation DELIVERY_QUEST =
      new ResourceLocation("dqse_test", "delivery_quest");
  private static final ResourceLocation GUIDE_DIALOG = new ResourceLocation("dqse_test", "guide");
  private static final ResourceLocation GUIDE_STORY =
      new ResourceLocation("dqse_test", "guide_story");
  private static final ResourceLocation DISPLAY_STORY =
      new ResourceLocation("dqse_example", "builtin_intro");
  private static final BlockPos TARGET_BLOCK = new BlockPos(1, 1, 1);
  private static final String UNKNOWN_ID = "dqse_test:does_not_exist";
  private static final int FAILED = 0;

  private CommandGameTestHelper() {}

  public static void testCommandsNeedOperatorLevel(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      CommandSourceStack source = environment.player().createCommandSourceStack();
      CommandNode<CommandSourceStack> root =
          environment
              .server()
              .getCommands()
              .getDispatcher()
              .getRoot()
              .getChild(Constants.MOD_COMMAND);
      CommandNode<CommandSourceStack> quest = root.getChild("quest");
      CommandNode<CommandSourceStack> claim = quest.getChild("claim");
      environment.assertTrue("Players can claim their rewards", claim.canUse(source));

      List<CommandNode<CommandSourceStack>> operatorCommands = new ArrayList<>();
      operatorCommands.addAll(root.getChildren());
      operatorCommands.addAll(quest.getChildren());
      operatorCommands.removeAll(List.of(quest, claim));
      environment.assertTrue("Commands are registered", !operatorCommands.isEmpty());
      for (CommandNode<CommandSourceStack> command : operatorCommands) {
        environment.assertTrue(
            command.getName() + " is blocked for players", !command.canUse(source));
        environment.assertTrue(
            command.getName() + " is blocked below level 2",
            !command.canUse(source.withPermission(1)));
        environment.assertTrue(
            command.getName() + " is allowed for operators",
            command.canUse(source.withPermission(2)));
      }
      environment.assertEquals(
          "Typed command is refused", FAILED, environment.player().runCommand("dqse list", 1));
    }
  }

  public static void testFactCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      player.runCommand("dqse fact set dqse_test.number 42");
      environment.assertEquals(
          "Value is typed", Optional.of(FactValue.of(42L)), environment.fact("dqse_test.number"));
      player.runCommand("dqse fact get dqse_test.number");
      environment.assertTrue("Value is shown", player.hasMessage("dqse_test.number = 42 [long]"));

      String staleMemory = DialogMemoryKeys.DIALOG_PREFIX + "removed_dialog";
      environment.setFact(staleMemory, FactValue.of(true));
      SessionManager.openDialogSession(player, GUIDE_DIALOG, Optional.empty());
      player.runCommand("dqse debug player");
      environment.assertTrue(
          "Internal facts are only counted", player.hasMessage("Facts (1, plus 2 internal)"));

      player.runCommand("dqse fact prune " + player.getScoreboardName());
      environment.assertMessage("One stale memory is removed", player, "removed 1 ");
      environment.assertTrue("Stale memory is gone", environment.fact(staleMemory).isEmpty());
      environment.assertTrue(
          "Authored facts stay", environment.fact("dqse_test.number").isPresent());

      player.runCommand("dqse fact remove dqse_test.number");
      environment.assertTrue("Fact is removed", environment.fact("dqse_test.number").isEmpty());
      player.runCommand("dqse fact get dqse_test.number");
      environment.assertTrue("Missing fact is reported", player.hasMessage("not found"));
    }
  }

  public static void testFactSuggestionsOmitInternalFacts(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      environment.setFact("dqse_test.number", FactValue.of(42L));
      environment.setFact("dqse_test:quoted", FactValue.of(42L));
      environment.setFact(
          DialogMemoryKeys.DIALOG_PREFIX + "removed_dialog", FactValue.of(true));

      CommandDispatcher<CommandSourceStack> dispatcher =
          environment.server().getCommands().getDispatcher();
      CommandSourceStack source = player.createCommandSourceStack().withPermission(2);
      List<String> suggestedKeys =
          dispatcher
              .getCompletionSuggestions(
                  dispatcher.parse(Constants.MOD_COMMAND + " fact get ", source))
              .join()
              .getList()
              .stream()
              .map(Suggestion::getText)
              .toList();

      environment.assertEquals(
          "Only authored facts are suggested",
          List.of("\"dqse_test:quoted\"", "dqse_test.number"),
          suggestedKeys);
    }
  }

  public static void testQuestCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer operator = environment.player();
      RecordingServerPlayer target = environment.addPlayer();
      String questArguments = DELIVERY_QUEST + " " + target.getScoreboardName();

      operator.runCommand("dqse quest state " + questArguments);
      environment.assertMessage("Not started yet", operator, "-> NOT_STARTED");
      environment.assertEquals(
          "Start succeeds", 1, operator.runCommand("dqse quest start " + questArguments));
      environment.assertTrue(
          "Only the target gets the quest",
          environment.playerState().getQuest(DELIVERY_QUEST) == null);
      operator.runCommand("dqse quest state " + questArguments);
      environment.assertMessage("State lists the steps", operator, "collect=ACTIVE 0/3");

      environment.assertEquals(
          "Complete succeeds", 1, operator.runCommand("dqse quest complete " + questArguments));
      environment.assertEquals(
          "Quest is completed",
          QuestState.COMPLETED,
          PlayerStateService.get(target.getUUID())
              .orElseThrow()
              .getQuest(DELIVERY_QUEST)
              .state());
      environment.assertEquals(
          "Item reward", 2, target.getInventory().countItem(Items.EMERALD));
      environment.assertEquals("Experience reward", 10, target.totalExperience);

      environment.assertEquals(
          "Unknown quest fails", FAILED, operator.runCommand("dqse quest start " + UNKNOWN_ID));
      environment.assertTrue(
          "Reason is shown", operator.hasMessage("quest definition is not loaded"));
      environment.assertEquals(
          "Completing an unknown quest fails",
          FAILED,
          operator.runCommand("dqse quest complete " + UNKNOWN_ID));
    }
  }

  public static void testQuestResetCommand(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      QuestProgressSync.register();
      RecordingServerPlayer operator = environment.player();
      RecordingServerPlayer target = environment.addPlayer();
      String questArguments = DELIVERY_QUEST + " " + target.getScoreboardName();
      operator.runCommand("dqse quest start " + questArguments);
      operator.runCommand("dqse quest complete " + questArguments);

      environment.assertEquals(
          "Reset succeeds", 1, operator.runCommand("dqse quest reset " + questArguments));
      environment.assertTrue(
          "Progress is gone",
          !PlayerStateService.get(target.getUUID()).orElseThrow().hasQuest(DELIVERY_QUEST));
      environment.assertEquals(
          "Client is told",
          QuestState.NOT_STARTED,
          environment.lastPacket(QuestDeltaPacket.class).questState());
      environment.assertEquals(
          "Nothing left to reset",
          FAILED,
          operator.runCommand("dqse quest reset " + questArguments));

      operator.runCommand("dqse quest start " + questArguments);
      operator.runCommand("dqse quest complete " + questArguments);
      environment.assertEquals(
          "Reward is granted for the new run", 4, target.getInventory().countItem(Items.EMERALD));
    }
  }

  public static void testMemoryResetCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer operator = environment.player();
      RecordingServerPlayer target = environment.addPlayer();
      PlayerState targetState = PlayerStateService.get(target.getUUID()).orElseThrow();
      String onceFact =
          InteractionDefinitionExecutor.onceFactKey(new ResourceLocation("test", "once"));
      targetState.setFact(FactScope.PLAYER, "test.authored", FactValue.of(1L));
      targetState.setFact(FactScope.PLAYER, onceFact, FactValue.of(true));
      SessionManager.openDialogSession(target, GUIDE_DIALOG, Optional.empty());
      environment.assertEquals(
          "Visited node is remembered", 3, targetState.factsForScope(FactScope.PLAYER).size());

      operator.runCommand("dqse dialog reset " + target.getScoreboardName());
      environment.assertMessage("One node is forgotten", operator, "removed 1 ");
      environment.assertEquals(
          "Only dialog memory is removed",
          Set.of("test.authored", onceFact),
          targetState.factsForScope(FactScope.PLAYER).keySet());

      operator.runCommand("dqse interactions reset " + target.getScoreboardName());
      environment.assertEquals(
          "Once-interactions are removed",
          Set.of("test.authored"),
          targetState.factsForScope(FactScope.PLAYER).keySet());
    }
  }

  public static void testDialogAndStoryCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      player.runCommand("dqse dialog open " + GUIDE_DIALOG + " " + player.getScoreboardName());
      environment.assertMessage("One player is reported", player, "for 1 player(s)");
      environment.assertEquals(
          "Dialog opens for the target",
          GUIDE_DIALOG,
          environment.lastPacket(DialogSessionPacket.class).dialogId());
      player.runCommand("dqse debug trace");
      environment.assertTrue(
          "Trace shows the dialog", player.hasMessage(GUIDE_DIALOG.toString()));
      environment.assertEquals(
          "Unknown dialog fails", FAILED, player.runCommand("dqse dialog open " + UNKNOWN_ID));

      player.runCommand("dqse story open " + GUIDE_STORY);
      environment.assertEquals(
          "Interactive story opens",
          GUIDE_STORY,
          environment.lastPacket(OpenStorySessionPacket.class).storyId());
      environment.assertEquals(
          "Display stories are no interactive stories",
          FAILED,
          player.runCommand("dqse story open " + DISPLAY_STORY));
      player.runCommand("dqse story preview " + DISPLAY_STORY);
      environment.assertEquals(
          "Preview opens the display story",
          DISPLAY_STORY,
          environment.lastPacket(OpenClientStoryPacket.class).storyId());
    }
  }

  public static void testReloadReportsIssues(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      player.runCommand("dqse reload");
      environment.assertMessage(
          "Reload names the number of issues",
          player,
          "Reloaded data packs with "
              + countIssues(IssueSeverity.ERROR)
              + " error(s) and "
              + countIssues(IssueSeverity.WARNING)
              + " warning(s).");
    }
  }

  private static long countIssues(IssueSeverity severity) {
    return ContentIssueTracker.issues().stream()
        .filter(issue -> issue.severity() == severity)
        .count();
  }

  public static void testBlockCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      String position = coordinates(blockPos);

      player.runCommand("dqse block set dialog " + position + " " + GUIDE_DIALOG);
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertEquals(
          "Block opens the dialog",
          GUIDE_DIALOG,
          environment.lastPacket(DialogSessionPacket.class).dialogId());

      player.runCommand("dqse block set interactive " + position + " " + GUIDE_STORY);
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertEquals(
          "Block opens the interactive story",
          GUIDE_STORY,
          environment.lastPacket(OpenStorySessionPacket.class).storyId());

      player.runCommand("dqse block set story " + position + " " + DISPLAY_STORY);
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "Block opens the story", environment.network().has(OpenClientStoryPacket.class));
      player.runCommand("dqse block info " + position);
      environment.assertTrue("Info names the story", player.hasMessage(DISPLAY_STORY.toString()));

      player.runCommand("dqse block clear " + position);
      environment.network().clear();
      InteractionEvents.handleRightClickBlock(player, blockPos, helper.getLevel());
      environment.assertTrue(
          "Cleared block does nothing", environment.network().captured().isEmpty());
      player.runCommand("dqse block info " + position);
      environment.assertTrue(
          "Info reports nothing", player.hasMessage("No block interaction registered"));
    }
  }

  public static void testHolopadCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(
          TARGET_BLOCK,
          BuiltInRegistries.BLOCK.get(
              new ResourceLocation(Constants.MOD_ID, Constants.HOLOPAD)));
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      String position = coordinates(blockPos);

      useBlock(helper, player, blockPos);
      environment.assertTrue(
          "Unconfigured holopad does nothing", environment.network().captured().isEmpty());

      player.runCommand(
          "dqse holopad set story " + position + " " + DISPLAY_STORY + " dqse_example:neon");
      useBlock(helper, player, blockPos);
      environment.assertEquals(
          "Holopad opens the story with its theme",
          new OpenClientStoryPacket(DISPLAY_STORY, new ResourceLocation("dqse_example", "neon")),
          environment.lastPacket(OpenClientStoryPacket.class));

      player.runCommand("dqse holopad set interactive " + position + " " + GUIDE_STORY);
      useBlock(helper, player, blockPos);
      environment.assertTrue(
          "Holopad opens the interactive story",
          environment.network().has(OpenStorySessionPacket.class));
      player.runCommand("dqse holopad info " + position);
      environment.assertTrue("Info names the story", player.hasMessage(GUIDE_STORY.toString()));

      player.runCommand("dqse holopad clear " + position);
      environment.assertTrue(
          "Mapping is gone",
          !InteractionSavedData.get(environment.server())
              .hasInteraction(
                  BlockUUID.fromBlockPos(helper.getLevel().dimension(), blockPos),
                  InteractionEventType.ON_HOLOPAD_USE));
    }
  }

  public static void testMarkerCommandsOnBlock(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(TARGET_BLOCK);
      lookDownOn(player, blockPos);

      environment.assertEquals(
          "Unknown item fails", FAILED, player.runCommand("dqse marker set " + UNKNOWN_ID));
      environment.assertEquals(
          "Bad tint fails",
          FAILED,
          player.runCommand("dqse marker set minecraft:beacon 1.0 0.5 \"red\""));
      environment.assertTrue("Expected format is shown", player.hasMessage("#RRGGBB"));

      player.runCommand("dqse marker set minecraft:beacon 1.5 0.25 \"#102030\"");
      List<MarkerDefinition> markers = MarkerSavedData.get(environment.server()).all();
      environment.assertEquals("One marker is placed", 1, markers.size());
      MarkerDefinition marker = markers.get(0);
      environment.assertEquals(
          "Marker sits on the block",
          new MarkerTarget.BlockTarget(helper.getLevel().dimension().location(), blockPos),
          marker.target());
      environment.assertEquals("Scale", 1.5f, marker.appearance().scale());
      environment.assertEquals("Alpha", 0.25f, marker.appearance().alpha());
      environment.assertEquals("Tint", 0xFF102030, marker.appearance().tintColor());

      player.runCommand("dqse marker list");
      environment.assertTrue("List shows it", player.hasMessage("minecraft:beacon"));
      player.runCommand("dqse marker clear");
      environment.assertEquals(
          "Marker is removed", 0, MarkerSavedData.get(environment.server()).size());
      environment.assertEquals(
          "Nothing left to clear", FAILED, player.runCommand("dqse marker clear"));
    }
  }

  public static void testMarkerCommandOnEntity(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      Pig pig = helper.spawn(EntityType.PIG, TARGET_BLOCK);
      lookDownOn(environment.player(), pig.blockPosition());

      environment.player().runCommand("dqse marker set minecraft:beacon");
      List<MarkerDefinition> markers = MarkerSavedData.get(environment.server()).all();
      environment.assertEquals("One marker is placed", 1, markers.size());
      environment.assertEquals(
          "Marker follows the entity",
          new MarkerTarget.EntityTarget(pig.getUUID()),
          markers.get(0).target());
    }
  }

  public static void testListClearAndOverviewCommands(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(TARGET_BLOCK, Blocks.STONE);
      String position = coordinates(helper.absolutePos(TARGET_BLOCK));
      player.runCommand("dqse block set dialog " + position + " " + GUIDE_DIALOG);

      player.runCommand("dqse list");
      environment.assertTrue("Wand binding is listed", player.hasMessage("[WAND/"));
      environment.assertTrue("Data pack binding is listed", player.hasMessage("[DATAPACK/"));

      player.runCommand("dqse interactions");
      environment.assertEquals(
          "Overview gets the wand binding",
          1,
          environment.lastPacket(SyncInteractionDataMessage.class).entries().size());
      environment.assertTrue(
          "Overview opens", environment.network().has(OpenOverviewScreenMessage.class));

      player.runCommand("dqse clear");
      environment.assertTrue(
          "Clear asks for confirmation", player.hasMessage("/dqse clear confirm"));
      player.runCommand("dqse list");
      environment.assertTrue("Nothing was removed yet", player.hasMessage("[WAND/"));
      player.runCommand("dqse clear confirm");
      environment.assertTrue("Clear reports the count", player.hasMessage("Cleared 1 "));
      player.runCommand("dqse list");
      environment.assertTrue("Wand binding is gone", !player.hasMessage("[WAND/"));
    }
  }

  public static void testBundledContentValidates(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      int result = player.runCommand("dqse validate");
      environment.assertTrue("Validation found errors: " + player.messages(), result == 1);
      environment.assertTrue(
          "Content was loaded", !player.hasMessage("0 dialog(s), 0 quest(s)"));
    }
  }

  public static void testUnknownTargetPlayerFails(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      String unknownPlayer = "nobody";
      for (String command :
          List.of(
              "dqse quest start " + DELIVERY_QUEST + " " + unknownPlayer,
              "dqse dialog open " + GUIDE_DIALOG + " " + unknownPlayer,
              "dqse fact prune " + unknownPlayer,
              "dqse debug player " + unknownPlayer)) {
        environment.assertEquals(command, FAILED, environment.player().runCommand(command));
      }
    }
  }

  private static void lookDownOn(RecordingServerPlayer player, BlockPos blockPos) {
    player.moveTo(
        blockPos.getX() + 0.5, blockPos.getY() + 2.0, blockPos.getZ() + 0.5, 0.0f, 90.0f);
  }

  private static void useBlock(
      GameTestHelper helper, RecordingServerPlayer player, BlockPos blockPos) {
    BlockState blockState = helper.getLevel().getBlockState(blockPos);
    blockState.use(
        helper.getLevel(),
        player,
        InteractionHand.MAIN_HAND,
        new BlockHitResult(Vec3.atCenterOf(blockPos), Direction.UP, blockPos, false));
  }

  private static String coordinates(BlockPos blockPos) {
    return blockPos.getX() + " " + blockPos.getY() + " " + blockPos.getZ();
  }
}
