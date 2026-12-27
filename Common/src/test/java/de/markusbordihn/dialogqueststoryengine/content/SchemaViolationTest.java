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

package de.markusbordihn.dialogqueststoryengine.content;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateCodec;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SchemaViolationTest {

  private static void assertAccepted(ContentType contentType, String json, boolean accepted) {
    List<String> violations =
        JsonSchemaCheck.of(contentType).violations(JsonParser.parseString(json));
    assertEquals(accepted, violations.isEmpty(), () -> json + ": " + violations);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"conditions\": {\"type\": \"dqse:has_item\", \"item\": \"a:b\"}     | true",
        "\"conditions\": {\"any\": [{\"type\": \"other_mod:mana\", \"x\": 1}]} | true",
        "\"_note\": \"comment\"                                             | true",
        "\"condition\": {\"type\": \"dqse:has_item\", \"item\": \"a:b\"}      | false",
        "\"conditions\": {\"type\": \"dqse:has_item\", \"itm\": \"a:b\"}      | false",
        "\"conditions\": {\"all\": [], \"any\": []}                         | false",
        "\"conditions\": {\"type\": \"dqse:fact_exists\", \"scope\": \"world\","
            + " \"fact\": \"a\"} | false",
        "\"actions\": [{\"item\": \"a:b\", \"count\": 2}]                     | true",
        "\"actions\": [{\"type\": \"other_mod:cast\", \"spell\": \"a\"}]      | true",
        "\"actions\": [{\"quest\": \"a:b\"}]                                | false",
        "\"actions\": [{\"item\": \"a:b\", \"cuont\": 2}]                     | false",
        "\"actions\": [{\"type\": \"dqse:give_item\", \"count\": 0}]          | false",
      })
  void dialogChoice(String field, boolean accepted) {
    assertAccepted(
        ContentType.DIALOG,
        "{\"schema\": 1, \"start_node\": \"a\", \"nodes\": {\"a\": {\"speaker_key\": \"s\","
            + " \"text_key\": \"t\", \"choices\": [{\"id\": \"b\", \"label_key\": \"l\", "
            + field
            + "}]}}}",
        accepted);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"visibility\": {\"when\": {\"all\": []}}                           | true",
        "\"visibility\": {\"all\": []}                                     | true",
        "\"visibility\": {\"type\": \"dqse:weather\", \"weather\": \"rain\"}   | true",
        "\"visibility\": {\"wen\": {\"all\": []}}                            | false",
        "\"steps\": {\"a\": {\"type\": \"other_mod:fish\", \"pond\": \"b\"}}     | true",
        "\"steps\": {\"a\": {\"type\": \"dqse:manual\", \"require\": [\"b\"]}}   | false",
        "\"steps\": {\"Talk To Bob\": {\"type\": \"dqse:manual\"}}           | false",
      })
  void questLogic(String field, boolean accepted) {
    String steps = field.startsWith("\"steps\"") ? "" : "\"steps\": {}, ";
    assertAccepted(
        ContentType.QUEST,
        "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
            + " \"logic\": {"
            + steps
            + field
            + "}}",
        accepted);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "{\"type\": \"dqse:item\", \"item\": \"a:b\", \"count\": 2}   | true",
        "{\"type\": \"other_mod:mana\", \"mana\": 5}              | true",
        "{\"item\": \"a:b\"}                                    | false",
        "{\"type\": \"dqse:experience\", \"amuont\": 5}           | false",
      })
  void questReward(String reward, boolean accepted) {
    assertAccepted(
        ContentType.QUEST,
        "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
            + " \"logic\": {\"steps\": {}}, \"rewards\": {\"entries\": ["
            + reward
            + "]}}",
        accepted);
  }

  @Test
  void savedPlayerStateMatchesItsSchema() {
    ResourceLocation questId = new ResourceLocation("test", "quest");
    PlayerState playerState = new PlayerState(new UUID(1, 2));
    for (FactValue value :
        List.of(
            FactValue.of(true),
            FactValue.of(3L),
            FactValue.of(1.5),
            FactValue.of("text"),
            FactValue.of(questId))) {
      playerState.setFact(FactScope.PLAYER, value.type().name(), value);
    }
    QuestProgress questProgress = new QuestProgress(QuestState.ACTIVE);
    questProgress.putStep("step", StepProgress.active(5));
    playerState.putQuestDirect(questId, questProgress);
    playerState.unlockStory(questId);
    playerState.markStoryRead(questId);
    playerState.restoreTrackedQuestId(questId);

    CompoundTag saved =
        PlayerStateCodec.toNbt(playerState).getCompound("dialog_quest_and_story_engine");

    assertEquals(
        List.of(),
        JsonSchemaCheck.load("player/player_state")
            .violations(NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, saved)));
  }
}
