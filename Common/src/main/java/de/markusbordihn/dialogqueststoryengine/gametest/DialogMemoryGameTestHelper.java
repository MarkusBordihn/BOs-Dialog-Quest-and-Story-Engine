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
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.data.debug.TraceEventType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.debug.ExecutionTraceService;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionDefinitionExecutor;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.SessionRejectedPacket;
import de.markusbordihn.dialogqueststoryengine.session.DialogSession;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.advancements.Advancement;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class DialogMemoryGameTestHelper {

  private static final ResourceLocation KEEPER_ID = new ResourceLocation("test", "keeper");
  private static final ResourceLocation SMITH_ID = new ResourceLocation("test", "smith");
  private static final ResourceLocation ADVANCEMENT_ID =
      new ResourceLocation("minecraft", "story/root");
  private static final String SMITH_FACT = "smith_known";
  private static final int NOON = 6000;
  private static final int MIDNIGHT = 18000;

  private static final String KEEPER_JSON =
      """
      {
        "schema": 1,
        "start_node": "start",
        "nodes": {
          "start": {
            "speaker_key": "keeper",
            "text_key": "first_visit",
            "variants": [
              {
                "text_key": "at_night",
                "priority": 10,
                "conditions": [{"type": "dqse:time_of_day", "time": "night"}]
              },
              {
                "text_key": "second_visit",
                "conditions": [
                  {"type": "dqse:dialog_node_visited", "dialog": "test:keeper", "node": "start"}
                ]
              }
            ],
            "choices": [
              {"id": "gift", "label_key": "gift", "once": true, "next": "start"},
              {
                "id": "sealed",
                "label_key": "sealed",
                "unavailable": "lock",
                "unavailable_reason_key": "needs_advancement",
                "once": true,
                "conditions": [
                  {"type": "dqse:advancement", "advancement": "minecraft:story/root"}
                ],
                "next": "start"
              },
              {"id": "leave", "label_key": "leave", "close": true}
            ]
          }
        }
      }
      """;

  private static final String SMITH_JSON =
      """
      {
        "schema": 1,
        "start_node": "start",
        "nodes": {"start": {"speaker_key": "smith", "text_key": "smith", "choices": []}}
      }
      """;

  private static final String ROUTER_JSON =
      """
      {
        "schema": 1,
        "event": "on_player_join",
        "binding": {"kind": "player"},
        "dialogs": [
          {"dialog": "test:keeper"},
          {
            "dialog": "test:smith",
            "priority": 10,
            "conditions": [
              {
                "type": "dqse:fact_equals", "scope": "player", "fact": "smith_known",
                "value": true
              }
            ]
          }
        ]
      }
      """;

  private DialogMemoryGameTestHelper() {}

  public static void testMemorySurvivesRelog(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper);
        DialogsAtNoon dialogs = DialogsAtNoon.install(helper)) {
      ServerPlayer player = environment.player();
      UUID playerUuid = player.getUUID();
      DialogSession session = SessionManager.openDialogSession(player, KEEPER_ID, Optional.empty());
      environment.assertEquals(
          "First visit shows the base text", "first_visit", shownTextKey(environment));

      SessionManager.submitChoice(player, session.sessionId(), "gift", 99);
      environment.assertEquals(
          "Stale submit must not store a selection", 1L, recordedMemories(playerUuid));
      SessionManager.submitChoice(player, session.sessionId(), "gift", session.revision());
      SessionManager.submitChoice(player, session.sessionId(), "gift", session.revision());
      environment.assertEquals(
          "Repeated submit must not store twice", 2L, recordedMemories(playerUuid));
      SessionManager.closeSession(player, session.sessionId());

      CompoundTag savedState = PlayerStateService.getPlayerDataForSave(playerUuid);
      PlayerStateService.markPlayerDataSaved(playerUuid);
      PlayerStateService.onPlayerLoggedOut(playerUuid);
      environment.assertTrue(
          "State should be evicted on logout", !PlayerStateService.isLoaded(playerUuid));
      PlayerStateService.onPlayerDataLoaded(playerUuid, savedState);

      SessionManager.openDialogSession(player, KEEPER_ID, Optional.empty());
      environment.assertEquals(
          "Visit is remembered", "second_visit", shownTextKey(environment));
      environment.assertEquals(
          "Once choice stays hidden",
          List.of("leave"),
          environment.lastPacket(DialogSessionPacket.class).availableChoiceIds());
    }
  }

  public static void testNightFlipsVariant(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper);
        DialogsAtNoon dialogs = DialogsAtNoon.install(helper)) {
      helper.getLevel().setDayTime(MIDNIGHT);
      SessionManager.openDialogSession(environment.player(), KEEPER_ID, Optional.empty());
      environment.assertEquals(
          "Night variant wins by priority", "at_night", shownTextKey(environment));

      helper.getLevel().setDayTime(NOON);
      SessionManager.openDialogSession(environment.player(), KEEPER_ID, Optional.empty());
      environment.assertEquals(
          "Daytime uses the next match", "second_visit", shownTextKey(environment));
    }
  }

  public static void testLockedChoiceIsRejectedUntilAdvancement(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper);
        DialogsAtNoon dialogs = DialogsAtNoon.install(helper)) {
      ServerPlayer player = environment.player();
      DialogSession session = SessionManager.openDialogSession(player, KEEPER_ID, Optional.empty());
      environment.assertTrue(
          "Locked choice is sent with its reason",
          environment.lastPacket(DialogSessionPacket.class).choices().stream()
              .anyMatch(
                  choice ->
                      choice.locked()
                          && choice.choiceId().equals("sealed")
                          && choice.lockReasonKey().equals(Optional.of("needs_advancement"))));

      UiActionTestDriver.pressChoice(player, session.sessionId(), "sealed", session.revision());
      environment.assertEquals(
          "Forged submit of a locked choice is rejected",
          SessionRejectionReason.CONDITION_FAILED,
          environment.lastPacket(SessionRejectedPacket.class).reason());

      Advancement advancement =
          environment.server().getAdvancements().getAdvancement(ADVANCEMENT_ID);
      for (String criterion : advancement.getCriteria().keySet()) {
        player.getAdvancements().award(advancement, criterion);
      }
      SessionManager.openDialogSession(player, KEEPER_ID, Optional.empty());
      environment.assertTrue(
          "Advancement unlocks the choice",
          environment
              .lastPacket(DialogSessionPacket.class)
              .availableChoiceIds()
              .contains("sealed"));
    }
  }

  public static void testInteractionOpensHighestMatchingDialog(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper);
        DialogsAtNoon dialogs = DialogsAtNoon.install(helper)) {
      InteractionDefinition router =
          InteractionContentParser.parse(
                  new ResourceLocation("test", "router"),
                  "router.json",
                  JsonParser.parseString(ROUTER_JSON).getAsJsonObject())
              .value()
              .orElseThrow();

      InteractionDefinitionExecutor.execute(router, environment.player(), environment.server());
      environment.assertEquals(
          "Default dialog opens",
          KEEPER_ID,
          environment.lastPacket(DialogSessionPacket.class).dialogId());

      environment.setFact(SMITH_FACT, FactValue.of(true));
      InteractionDefinitionExecutor.execute(router, environment.player(), environment.server());
      environment.assertEquals(
          "Higher priority dialog opens",
          SMITH_ID,
          environment.lastPacket(DialogSessionPacket.class).dialogId());
    }
  }

  private static String shownTextKey(GameTestEnvironment environment) {
    return environment.lastPacket(DialogSessionPacket.class).textKey();
  }

  private static long recordedMemories(UUID playerUuid) {
    return ExecutionTraceService.entries(playerUuid).stream()
        .filter(entry -> entry.eventType() == TraceEventType.MEMORY_RECORDED)
        .count();
  }

  private record DialogsAtNoon(
      ServerLevel level,
      long previousDayTime,
      Map<ResourceLocation, DialogDefinition> previousDialogs)
      implements AutoCloseable {

    private static DialogsAtNoon install(GameTestHelper helper) {
      ServerLevel level = helper.getLevel();
      Map<ResourceLocation, DialogDefinition> previousDialogs =
          DialogRegistryTestSupport.install(
              Map.of(
                  KEEPER_ID, parseDialog(KEEPER_ID, KEEPER_JSON),
                  SMITH_ID, parseDialog(SMITH_ID, SMITH_JSON)));
      long previousDayTime = level.getDayTime();
      level.setDayTime(NOON);
      return new DialogsAtNoon(level, previousDayTime, previousDialogs);
    }

    private static DialogDefinition parseDialog(ResourceLocation dialogId, String json) {
      return DialogContentParser.parse(
              dialogId, dialogId + ".json", JsonParser.parseString(json).getAsJsonObject())
          .value()
          .orElseThrow();
    }

    @Override
    public void close() {
      this.level.setDayTime(this.previousDayTime);
      DialogRegistryTestSupport.restore(this.previousDialogs);
    }
  }
}
