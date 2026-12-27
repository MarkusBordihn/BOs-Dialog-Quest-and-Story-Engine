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

package de.markusbordihn.dialogqueststoryengine.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.BuiltinConditions;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DialogReferenceValidatorTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "guide");

  @BeforeAll
  static void registerBuiltins() {
    BuiltinConditions.register();
  }

  private static DialogDefinition guideDialog() {
    DialogChoiceDefinition repeatable =
        new DialogChoiceDefinition(
            "repeatable", "label", ConditionGroup.ALWAYS_TRUE, ActionList.EMPTY, Optional.empty());
    DialogChoiceDefinition once =
        new DialogChoiceDefinition(
            "once",
            "label",
            ConditionGroup.ALWAYS_TRUE,
            ActionList.EMPTY,
            Optional.empty(),
            false,
            true);
    return new DialogDefinition(
        DIALOG_ID,
        1,
        "start",
        Map.of(
            "start", new DialogNodeDefinition("start", "npc", "text", List.of(repeatable, once))));
  }

  private static ParseResult<InteractionDefinition> parseInteraction(String dialogs) {
    return InteractionContentParser.parse(
        new ResourceLocation("test", "router"),
        "test.json",
        JsonParser.parseString(
                "{\"schema\":1,\"event\":\"on_player_join\",\"binding\":{\"kind\":\"player\"},"
                    + "\"dialogs\":["
                    + dialogs
                    + "]}")
            .getAsJsonObject());
  }

  private static List<IssueCode> validate(String dialogs) {
    return validate(parseInteraction(dialogs).value().orElseThrow());
  }

  private static List<IssueCode> validate(InteractionDefinition interaction) {
    return DialogReferenceValidator.validateContent(
            List.of(),
            List.of(guideDialog()),
            List.of(interaction),
            List.of(),
            List.of())
        .stream()
        .map(ContentIssue::code)
        .toList();
  }

  private static String entryWithCondition(String condition) {
    return "{\"dialog\":\"test:guide\",\"conditions\":[" + condition + "]}";
  }

  private static String choiceSelected(String choiceId) {
    return "{\"type\":\"dqse:dialog_choice_selected\",\"dialog\":\"test:guide\","
        + "\"node\":\"start\",\"choice\":\""
        + choiceId
        + "\"}";
  }

  @Test
  void resolvedReferences_reportNothing() {
    assertTrue(validate(entryWithCondition(choiceSelected("once"))).isEmpty());
  }

  @Test
  void brokenReferences_areReportedByKind() {
    assertEquals(
        List.of(IssueCode.UNKNOWN_DIALOG_REFERENCE), validate("{\"dialog\":\"test:missing\"}"));
    assertEquals(
        List.of(IssueCode.UNKNOWN_DIALOG_NODE_REFERENCE),
        validate(
            entryWithCondition(
                "{\"type\":\"dqse:dialog_node_visited\",\"dialog\":\"test:guide\","
                    + "\"node\":\"missing\"}")));
    assertEquals(
        List.of(IssueCode.UNKNOWN_DIALOG_CHOICE_REFERENCE),
        validate(entryWithCondition(choiceSelected("missing"))));
    assertEquals(
        List.of(IssueCode.DIALOG_CHOICE_NOT_REMEMBERED),
        validate(entryWithCondition(choiceSelected("repeatable"))));
  }

  @Test
  void openDialogActions_areChecked() {
    BiFunction<String, String, InteractionDefinition> interactionOpening =
        (namespace, path) ->
            new InteractionDefinition(
                new ResourceLocation("test", "opener"),
                1,
                InteractionEventType.ON_PLAYER_JOIN,
                new InteractionBinding.PlayerBinding(),
                ConditionGroup.ALWAYS_TRUE,
                new ActionList(
                    List.of(new OpenDialogAction(new ResourceLocation(namespace, path)))),
                false,
                List.of());

    assertTrue(validate(interactionOpening.apply("test", "guide")).isEmpty());
    assertEquals(
        List.of(IssueCode.UNKNOWN_DIALOG_REFERENCE),
        validate(interactionOpening.apply("test", "missing")));
  }

  @Test
  void dialogList_isOrderedByPriorityAndNeedsDefault() {
    ParseResult<InteractionDefinition> complete =
        parseInteraction(
            "{\"dialog\":\"test:default\"},"
                + "{\"dialog\":\"test:late\",\"priority\":5,\"conditions\":["
                + choiceSelected("once")
                + "]}");
    assertTrue(complete.issues().isEmpty());
    assertEquals(
        List.of("test:late", "test:default"),
        complete.value().orElseThrow().dialogs().stream()
            .map(DialogEntry::dialogId)
            .map(ResourceLocation::toString)
            .toList());

    assertEquals(
        List.of(IssueCode.MISSING_DEFAULT_DIALOG),
        parseInteraction(entryWithCondition(choiceSelected("once"))).issues().stream()
            .map(ContentIssue::code)
            .toList());
  }
}
