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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.content.marker.MarkerContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentParser;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Invalid values are reported instead of being replaced quietly")
class InvalidValueReportTest {

  private static final ResourceLocation ID = new ResourceLocation("test", "content");
  private static final String FILE = "content.json";

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  private static JsonObject json(String text) {
    return JsonParser.parseString(text).getAsJsonObject();
  }

  private static void assertReported(ParseResult<?> result, String field, boolean loaded) {
    assertTrue(
        result.issues().stream()
            .anyMatch(
                issue ->
                    issue.severity() == IssueSeverity.ERROR && field.equals(issue.field())),
        () -> "Missing error for " + field + ": " + result.issues());
    assertEquals(loaded, result.isSuccess());
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"completion_policy\": \"all_step\"      | logic.completion_policy    | true",
        "\"completion_policy\": 3                 | logic.completion_policy    | true",
        "\"prerequisites\": {\"mode\": \"one\"}     | logic.prerequisites.mode   | true",
        "\"prerequisites\": [\"test:other\"]      | logic.prerequisites        | false",
        "\"prerequisites\": {\"quests\": \"a:b\"}   | logic.prerequisites.quests | false",
        "\"prerequisites\": {\"quests\": [\"A B\"]} | logic.prerequisites.quests | false",
        "\"visibility\": true                    | visibility                 | true",
        "\"visibility\": {}                      | type                       | true",
      })
  void questLogic(String field, String issueField, boolean loaded) {
    assertReported(
        QuestContentParser.parse(
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
                    + " \"logic\": {\"steps\": {\"a\": {\"type\": \"dqse:manual\"}}, "
                    + field
                    + "}}")),
        issueField,
        loaded);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"on_complete\": {}                     | on_complete",
        "\"narrative\": \"arc\"                    | narrative",
        "\"rewards\": {\"claim_mode\": \"hand\"}    | rewards.claim_mode",
        "\"rewards\": {\"entries\": {}}            | rewards.entries",
      })
  void questRoot(String field, String issueField) {
    assertReported(
        QuestContentParser.parse(
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
                    + " \"logic\": {\"steps\": {\"a\": {\"type\": \"dqse:manual\"}}}, "
                    + field
                    + "}")),
        issueField,
        true);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"actions\": {}  | nodes.start.choices[0].actions",
        "\"next\": [\"a\"] | nodes.start.choices[0].next",
        "\"next\": 5      | nodes.start.choices[0].next",
      })
  void dialogChoice(String field, String issueField) {
    assertReported(
        DialogContentParser.parse(
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"start_node\": \"start\", \"nodes\": {\"start\": {"
                    + "\"speaker_key\": \"s\", \"text_key\": \"t\", \"choices\": [{\"id\": \"a\","
                    + " \"label_key\": \"l\", "
                    + field
                    + "}]}}}")),
        issueField,
        true);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"binding\": \"player\"                                                 | binding | false",
        "\"actions\": \"none\"                                                   | actions | true",
        "\"actions\": [{\"item\": \"minecraft:stick\", \"count\": -2}]              | count   | true",
        "\"actions\": [{\"message\": \"hi\", \"speaker\": 4}]                      | speaker | true",
        "\"actions\": [{\"command\": \"say hi\", \"permission\": 9}]               | permission | true",
        "\"actions\": [{\"type\": \"dqse:display_title\", \"title\": \"t\","
            + " \"times\": {\"stay\": -1}}] | times.stay | true",
      })
  void interaction(String field, String issueField, boolean loaded) {
    assertReported(
        InteractionContentParser.parse(
            ID, FILE, json("{\"schema\": 1, \"event\": \"on_block_interact\", " + field + "}")),
        issueField,
        loaded);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "\"scale\": \"big\"  | appearance.scale",
        "\"offset\": 2     | appearance.offset",
        "\"spin\": \"yes\"   | appearance.spin",
      })
  void markerAppearance(String field, String issueField) {
    assertReported(
        MarkerContentParser.parse(
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"item\": \"minecraft:stick\", \"target\": {\"kind\":"
                    + " \"entity_type\", \"entity_type\": \"minecraft:villager\"},"
                    + " \"appearance\": {"
                    + field
                    + "}}")),
        issueField,
        true);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {"\"on_open\": {} | on_open", "\"choices\": {} | choices"})
  void interactiveStory(String field, String issueField) {
    assertReported(
        InteractiveStoryContentParser.parse(
            ID, FILE, json("{\"schema\": 1, \"display_story_id\": \"test:entry\", " + field + "}")),
        issueField,
        true);
  }

  @ParameterizedTest
  @CsvSource({"required, 0", "amount, \"many\"", "count, -3"})
  void stepAmount(String field, String value) {
    assertReported(
        QuestContentParser.parse(
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
                    + " \"logic\": {\"steps\": {\"a\": {\"type\": \"dqse:manual\", \""
                    + field
                    + "\": "
                    + value
                    + "}}}}")),
        "steps.a." + field,
        true);
  }
}
