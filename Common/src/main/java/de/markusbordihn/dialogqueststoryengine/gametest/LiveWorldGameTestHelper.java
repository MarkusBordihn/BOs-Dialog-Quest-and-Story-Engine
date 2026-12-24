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

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.config.FeedbackConfig;
import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import de.markusbordihn.dialogqueststoryengine.marker.MarkerService;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestChatFeedback;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public final class LiveWorldGameTestHelper {

  private static final String AUTO_MARKER_NAMESPACE = "dqse_auto";
  private static final String COMMAND_MARKER_NAMESPACE = "dqse_marker";

  private LiveWorldGameTestHelper() {}

  public static void testWeatherCondition(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      setWeather(level, 0.0f, 0.0f);
      assertWeather(environment, "clear");
      setWeather(level, 1.0f, 0.0f);
      assertWeather(environment, "rain");
      setWeather(level, 1.0f, 1.0f);
      assertWeather(environment, "thunder");
    } finally {
      setWeather(level, 0.0f, 0.0f);
    }
  }

  public static void testExperienceLevelCondition(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      String condition = "{\"type\": \"dqse:xp_level\", \"min\": 5, \"max\": 10}";
      environment.player().setExperienceLevels(4);
      environment.assertTrue("Below the range", !matches(environment, condition));
      environment.player().setExperienceLevels(5);
      environment.assertTrue("Lower bound", matches(environment, condition));
      environment.player().setExperienceLevels(11);
      environment.assertTrue("Above the range", !matches(environment, condition));
    }
  }

  public static void testItemConditions(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      String mainHand = "{\"type\": \"dqse:item_in_hand\", \"item\": \"minecraft:oak_planks\"}";
      String offHandTag =
          "{\"type\": \"dqse:item_in_hand\", \"item\": \"#minecraft:planks\","
              + " \"hand\": \"off_hand\"}";
      String threePlanks =
          "{\"type\": \"dqse:has_item\", \"item\": \"minecraft:oak_planks\", \"count\": 3}";
      environment.assertTrue("Empty hand", !matches(environment, mainHand));
      environment.assertTrue("Empty inventory", !matches(environment, threePlanks));

      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 2));
      environment.assertTrue("Main hand", matches(environment, mainHand));
      environment.assertTrue("Off hand is empty", !matches(environment, offHandTag));
      environment.assertTrue("Two are not three", !matches(environment, threePlanks));

      player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BIRCH_PLANKS));
      environment.assertTrue("Tag in the off hand", matches(environment, offHandTag));
      environment.assertTrue("Other planks do not count", !matches(environment, threePlanks));
      player.getInventory().add(new ItemStack(Items.OAK_PLANKS));
      environment.assertTrue("Three planks", matches(environment, threePlanks));
    }
  }

  public static void testPermissionLevelCondition(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      String condition = "{\"type\": \"dqse:permission_level\", \"level\": 2}";
      environment.assertTrue("Player", !matches(environment, condition));
      environment.player().setPermissionLevel(2);
      environment.assertTrue("Operator", matches(environment, condition));
    }
  }

  public static void testMarkerConfigSwitches(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
      BlockPos blockPos = helper.absolutePos(new BlockPos(1, 1, 1));
      player.moveTo(
          blockPos.getX() + 0.5, blockPos.getY() + 2.0, blockPos.getZ() + 0.5, 0.0f, 90.0f);
      player.runCommand("dqse marker set minecraft:beacon");
      player.runCommand("dqse quest start dqse_example:first_quest");

      environment.assertTrue(
          "Command marker is visible", hasMarker(environment, COMMAND_MARKER_NAMESPACE));
      environment.assertTrue(
          "Quest marker is visible", hasMarker(environment, AUTO_MARKER_NAMESPACE));

      MarkersConfig.configure(true, false, 64);
      environment.assertTrue(
          "Quest markers are off", !hasMarker(environment, AUTO_MARKER_NAMESPACE));
      environment.assertTrue(
          "Command marker stays", hasMarker(environment, COMMAND_MARKER_NAMESPACE));

      MarkersConfig.configure(false, true, 64);
      environment.assertEquals("All markers are off", List.of(), visibleMarkers(environment));
    }
  }

  public static void testQuestChatFeedbackSwitch(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      QuestChatFeedback.register();
      player.runCommand("dqse quest start dqse_test:delivery_quest");
      environment.assertTrue(
          "Start is announced",
          player.hasMessage("Quest started: dqse_test:delivery_quest"));

      FeedbackConfig.configure(false);
      player.runCommand("dqse quest complete dqse_test:delivery_quest");
      environment.assertTrue("Feedback is off", !player.hasMessage("Quest complete:"));
    }
  }

  private static boolean hasMarker(GameTestEnvironment environment, String namespace) {
    return visibleMarkers(environment).stream()
        .map(ClientMarker::id)
        .map(ResourceLocation::getNamespace)
        .anyMatch(namespace::equals);
  }

  private static List<ClientMarker> visibleMarkers(GameTestEnvironment environment) {
    return MarkerService.visibleMarkersFor(environment.player(), environment.playerState());
  }

  private static void setWeather(ServerLevel level, float rainLevel, float thunderLevel) {
    level.setRainLevel(rainLevel);
    level.setThunderLevel(thunderLevel);
  }

  private static void assertWeather(GameTestEnvironment environment, String expectedWeather) {
    for (String weather : List.of("clear", "rain", "thunder")) {
      environment.assertEquals(
          weather + " while " + expectedWeather,
          weather.equals(expectedWeather),
          matches(environment, "{\"type\": \"dqse:weather\", \"weather\": \"" + weather + "\"}"));
    }
  }

  private static boolean matches(GameTestEnvironment environment, String conditionJson) {
    List<ContentIssue> issues = new ArrayList<>();
    Condition condition =
        ConditionParser.parse(
            JsonParser.parseString(conditionJson),
            ContentType.DIALOG,
            new ResourceLocation("dqse_test", "live_condition"),
            "live_condition.json",
            issues);
    environment.assertEquals("Condition parses cleanly", List.of(), issues);
    return condition.evaluate(
        new ConditionContext(
            environment.player(), environment.playerState(), environment.server()));
  }
}
