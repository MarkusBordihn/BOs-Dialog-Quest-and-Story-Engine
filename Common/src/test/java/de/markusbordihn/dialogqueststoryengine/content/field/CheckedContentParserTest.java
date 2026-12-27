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

package de.markusbordihn.dialogqueststoryengine.content.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentParser;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.registry.ExtensionRegistry;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Unknown fields are reported and never open restricted content")
class CheckedContentParserTest {

  private static final ResourceLocation ID = new ResourceLocation("test", "content");
  private static final String FILE = "data/test/content.json";
  private static final String FACT = "{\"type\": \"dqse:fact_exists\", \"fact\": \"test:key\"}";

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  private static ParseResult<DialogDefinition> dialog(String nodeFields, String choiceFields) {
    String json =
        """
        {"schema": 1, "start_node": "start", "nodes": {"start": {
          "speaker_key": "s", "text_key": "t"%s,
          "choices": [{"id": "leave", "label_key": "l", "close": true%s}]}}}
        """
            .formatted(nodeFields, choiceFields);
    return CheckedContentParser.parse(
        ContentType.DIALOG,
        ID,
        FILE,
        json(json),
        root -> DialogContentParser.parse(ID, FILE, root));
  }

  private static ParseResult<QuestDefinition> quest(
      String logicFields, String step, String rootFields) {
    String json =
        """
        {"schema": 1, "display": {"title_key": "t", "description_key": "d"},
          "logic": {"steps": {"first": %s}%s}%s}
        """
            .formatted(step, logicFields, rootFields);
    return CheckedContentParser.parse(
        ContentType.QUEST, ID, FILE, json(json), root -> QuestContentParser.parse(ID, FILE, root));
  }

  private static ParseResult<InteractionDefinition> interaction(String fields) {
    String json =
        """
        {"schema": 1, "event": "on_player_join", "binding": {"kind": "player"}%s}
        """
            .formatted(fields);
    return CheckedContentParser.parse(
        ContentType.INTERACTION,
        ID,
        FILE,
        json(json),
        root -> InteractionContentParser.parse(ID, FILE, root));
  }

  private static JsonObject json(String text) {
    return JsonParser.parseString(text).getAsJsonObject();
  }

  private static ContentIssue onlyUnknownField(ParseResult<?> result) {
    List<ContentIssue> unknownFields =
        result.issues().stream().filter(issue -> issue.code() == IssueCode.UNKNOWN_FIELD).toList();
    assertEquals(1, unknownFields.size(), () -> "Issues: " + result.issues());
    return unknownFields.get(0);
  }

  private static void assertIssue(
      ContentIssue issue, IssueSeverity severity, String field, String suggestion) {
    assertEquals(severity, issue.severity());
    assertEquals(FILE, issue.file());
    assertEquals(field, issue.field());
    assertEquals(suggestion, issue.details().get("suggestion"));
  }

  @Test
  void misspeltChoiceConditionsLockTheChoice() {
    ParseResult<DialogDefinition> result = dialog("", ", \"condition\": [" + FACT + "]");

    assertIssue(
        onlyUnknownField(result),
        IssueSeverity.ERROR,
        "nodes.start.choices[0].condition",
        "conditions");
    assertFalse(
        result.value().orElseThrow().nodes().get("start").choices().get(0).conditions()
            .isUnconditional());
  }

  @Test
  void conditionsUnderAnUnrelatedNameLockTheNode() {
    ParseResult<DialogDefinition> result = dialog(", \"only_if\": " + FACT, "");

    assertEquals(IssueSeverity.ERROR, onlyUnknownField(result).severity());
    assertFalse(result.value().orElseThrow().nodes().get("start").conditions().isUnconditional());
  }

  @Test
  void misspeltFieldInsideAConditionLocksTheOwner() {
    ParseResult<InteractionDefinition> result =
        interaction(
            ", \"conditions\": [{\"type\": \"dqse:has_item\", \"item\": \"minecraft:stick\","
                + " \"cuont\": 5}]");

    assertIssue(
        onlyUnknownField(result), IssueSeverity.ERROR, "conditions[0].cuont", "count");
    assertEquals(
        json("{\"any\": []}"),
        lockedJson(
                ContentType.INTERACTION,
                "{\"conditions\": [{\"type\": \"dqse:has_item\", \"cuont\": 5}]}")
            .getAsJsonObject("conditions"));
  }

  private static JsonObject lockedJson(ContentType contentType, String text) {
    JsonObject[] parsedJson = new JsonObject[1];
    CheckedContentParser.parse(
        contentType,
        ID,
        FILE,
        json(text),
        root -> {
          parsedJson[0] = root;
          return ParseResult.success(root, List.of());
        });
    return parsedJson[0];
  }

  @Test
  void misspeltSettingIsAWarningAndKeepsTheContentOpen() {
    ParseResult<DialogDefinition> result = dialog(", \"presentaton\": {}", "");

    assertIssue(
        onlyUnknownField(result), IssueSeverity.WARNING, "nodes.start.presentaton", "presentation");
    assertTrue(result.value().orElseThrow().nodes().get("start").conditions().isUnconditional());
  }

  @Test
  void misspeltPrerequisitesRejectTheQuest() {
    String step = "{\"type\": \"dqse:manual\"}";

    assertFalse(quest(", \"prerequisite\": {\"quests\": [\"test:other\"]}", step, "").isSuccess());
    assertFalse(quest(", \"prerequisites\": {\"quest\": [\"test:other\"]}", step, "").isSuccess());
    assertFalse(
        quest("", "{\"type\": \"dqse:manual\", \"require\": [\"other\"]}", "").isSuccess());
  }

  @Test
  void conditionsOnAnActionLockTheOwningChoice() {
    String action = "{\"type\": \"dqse:close_session\", \"conditions\": [" + FACT + "]}";
    ParseResult<DialogDefinition> choice = dialog("", ", \"actions\": [" + action + "]");

    assertEquals(IssueSeverity.ERROR, onlyUnknownField(choice).severity());
    assertFalse(
        choice.value().orElseThrow().nodes().get("start").choices().get(0).conditions()
            .isUnconditional());
    assertFalse(
        quest("", "{\"type\": \"dqse:manual\"}", ", \"on_complete\": [" + action + "]")
            .isSuccess());
  }

  @Test
  void misspeltStoryChoiceConditionsLockTheChoice() {
    ParseResult<InteractiveStoryDefinition> result =
        CheckedContentParser.parse(
            ContentType.INTERACTIVE_STORY,
            ID,
            FILE,
            json(
                "{\"schema\": 1, \"display_story_id\": \"test:entry\", \"choices\": [{\"id\":"
                    + " \"a\", \"label_key\": \"l\", \"condtions\": ["
                    + FACT
                    + "]}]}"),
            root -> InteractiveStoryContentParser.parse(ID, FILE, root));

    assertIssue(
        onlyUnknownField(result), IssueSeverity.ERROR, "choices[0].condtions", "conditions");
    assertFalse(result.value().orElseThrow().choices().get(0).conditions().isUnconditional());
  }

  @Test
  void typesOfOtherModsAndNotesAreNotReported() {
    ParseResult<?> stepResult =
        quest("", "{\"type\": \"othermod:ritual\", \"altar\": \"stone\"}", ", \"_note\": \"x\"");
    ParseResult<?> actionResult =
        interaction(", \"actions\": [{\"type\": \"othermod:summon\", \"mob\": \"cat\"}]");

    assertTrue(
        stepResult.issues().stream().noneMatch(i -> i.code() == IssueCode.UNKNOWN_FIELD));
    assertTrue(
        actionResult.issues().stream().noneMatch(i -> i.code() == IssueCode.UNKNOWN_FIELD));
  }

  @Test
  void shorthandActionsAreChecked() {
    ContentIssue issue =
        onlyUnknownField(
            interaction(", \"actions\": [{\"message\": \"hi\", \"speakr\": \"Bob\"}]"));

    assertIssue(issue, IssueSeverity.WARNING, "actions[0].speakr", "speaker");
  }

  @Test
  void everyBuiltinTypeHasKnownFields() {
    assertCoversBuiltins(Registries.CONDITIONS, ContentFields.CONDITION_TYPES);
    assertCoversBuiltins(Registries.ACTIONS, ContentFields.ACTION_TYPES);
    assertCoversBuiltins(Registries.QUEST_STEPS, ContentFields.STEP_TYPES);
    assertCoversBuiltins(Registries.REWARDS, ContentFields.REWARD_TYPES);
  }

  private static void assertCoversBuiltins(
      ExtensionRegistry<?> registry, Map<ResourceLocation, ?> knownFields) {
    Collection<ResourceLocation> builtinTypes =
        registry.keys().stream()
            .filter(typeId -> typeId.getNamespace().equals(Constants.MOD_NAMESPACE))
            .collect(Collectors.toSet());
    assertEquals(builtinTypes, knownFields.keySet());
  }
}
