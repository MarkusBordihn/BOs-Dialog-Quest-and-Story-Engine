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

package de.markusbordihn.dialogqueststoryengine.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.config.DialogConfig;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDisplayEntry;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeVariant;
import de.markusbordihn.dialogqueststoryengine.data.dialog.UnavailableChoiceMode;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.condition.BuiltinConditions;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionalCandidate;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DialogNodeSelectionTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "selection");

  private final PlayerState playerState = new PlayerState(UUID.randomUUID());
  private final ConditionContext context = ConditionContext.ofTest(this.playerState);

  @BeforeAll
  static void registerBuiltins() {
    BuiltinConditions.register();
  }

  @AfterEach
  void restoreConfig() {
    DialogConfig.configure(UnavailableChoiceMode.HIDE);
  }

  private static ParseResult<DialogDefinition> parse(String nodes, String rootFields) {
    return DialogContentParser.parse(
        DIALOG_ID,
        "test.json",
        JsonParser.parseString(
                "{\"schema\":1,\"start_node\":\"start\","
                    + rootFields
                    + "\"nodes\":{"
                    + nodes
                    + "}}")
            .getAsJsonObject());
  }

  private static String node(String id, String fields) {
    return "\""
        + id
        + "\":{\"speaker_key\":\"s\",\"text_key\":\""
        + id
        + "\","
        + fields
        + "\"choices\":[]}";
  }

  private static String requires(String fact) {
    return "\"conditions\":[{\"type\":\"dqse:fact_exists\",\"scope\":\"player\",\"fact\":\""
        + fact
        + "\"}]";
  }

  private static List<IssueCode> issueCodes(ParseResult<DialogDefinition> result) {
    return result.issues().stream().map(ContentIssue::code).toList();
  }

  private void know(String fact) {
    this.playerState.setFact(FactScope.PLAYER, fact, FactValue.of(true));
  }

  private Optional<String> enter(DialogDefinition dialog, Optional<String> choiceFallback) {
    return DialogNodeEntrance.resolve(dialog, "start", choiceFallback, this.context)
        .map(DialogNodeDefinition::id);
  }

  private Optional<String> variantText(DialogNodeDefinition node) {
    return ConditionalCandidate.firstMatch(node.variants(), this.context)
        .map(DialogNodeVariant::textKey);
  }

  @Test
  void variants_useHighestPriorityThenDeclarationOrder() {
    ParseResult<DialogDefinition> result =
        parse(
            node(
                "start",
                "\"variants\":["
                    + "{\"text_key\":\"first\"," + requires("a") + "},"
                    + "{\"text_key\":\"second\"," + requires("a") + "},"
                    + "{\"text_key\":\"urgent\",\"priority\":10," + requires("b") + "}],"),
            "");
    DialogNodeDefinition start = result.value().orElseThrow().nodes().get("start");

    assertEquals(Optional.empty(), this.variantText(start));
    this.know("a");
    assertEquals(Optional.of("first"), this.variantText(start));
    this.know("b");
    assertEquals(Optional.of("urgent"), this.variantText(start));
  }

  @Test
  void parser_reportsShadowedVariantsAndRepeatedPriorities() {
    ParseResult<DialogDefinition> result =
        parse(
            node(
                "start",
                "\"variants\":["
                    + "{\"text_key\":\"always\",\"priority\":1},"
                    + "{\"text_key\":\"never\",\"priority\":1," + requires("a") + "}],"),
            "");

    assertTrue(result.isSuccess());
    assertTrue(issueCodes(result).contains(IssueCode.DUPLICATE_PRIORITY));
    ContentIssue shadowed =
        result.issues().stream()
            .filter(issue -> issue.code() == IssueCode.UNREACHABLE_CANDIDATE)
            .findFirst()
            .orElseThrow();
    assertEquals("nodes.start.variants[1]", shadowed.field());
  }

  @Test
  void entrance_followsFallbacksAndStopsOnLoops() {
    ParseResult<DialogDefinition> result =
        parse(
            node("start", requires("a") + ",\"fallback_next\":\"other\",")
                + ","
                + node("other", requires("b") + ",\"fallback_next\":\"start\",")
                + ","
                + node("open", ""),
            "");
    DialogDefinition dialog = result.value().orElseThrow();

    assertEquals(Optional.empty(), this.enter(dialog, Optional.empty()));
    assertEquals(Optional.of("open"), this.enter(dialog, Optional.of("open")));
    this.know("b");
    assertEquals(Optional.of("other"), this.enter(dialog, Optional.empty()));
    this.know("a");
    assertEquals(Optional.of("start"), this.enter(dialog, Optional.of("open")));
  }

  @Test
  void parser_reportsConditionalStartNodeWithoutFallback() {
    assertTrue(
        issueCodes(parse(node("start", requires("a") + ","), ""))
            .contains(IssueCode.MISSING_DIALOG_FALLBACK));
  }

  @Test
  void unavailableChoices_useChoiceThenDialogThenConfig() {
    String choices =
        "\"start\":{\"speaker_key\":\"s\",\"text_key\":\"t\",\"choices\":["
            + "{\"id\":\"free\",\"label_key\":\"l\"},"
            + "{\"id\":\"default\",\"label_key\":\"l\"," + requires("a") + "},"
            + "{\"id\":\"locked\",\"label_key\":\"l\",\"unavailable\":\"lock\","
            + "\"unavailable_reason_key\":\"reason\"," + requires("a") + "},"
            + "{\"id\":\"hidden\",\"label_key\":\"l\",\"unavailable\":\"hide\","
            + requires("a") + "}]}";
    DialogDefinition undecided = parse(choices, "").value().orElseThrow();
    DialogDefinition locking =
        parse(choices, "\"unavailable_choices\":\"lock\",").value().orElseThrow();

    assertEquals(List.of("free", "locked"), this.choiceIds(undecided));
    assertEquals(List.of("free", "default", "locked"), this.choiceIds(locking));
    assertEquals(
        DialogChoiceDisplayEntry.locked("locked", "l", Optional.of("reason")),
        this.project(undecided).get(1));

    DialogConfig.configure(UnavailableChoiceMode.LOCK);
    assertEquals(List.of("free", "default", "locked"), this.choiceIds(undecided));

    this.know("a");
    assertTrue(this.project(undecided).stream().noneMatch(DialogChoiceDisplayEntry::locked));
  }

  private List<DialogChoiceDisplayEntry> project(DialogDefinition dialog) {
    return DialogChoiceProjection.project(dialog, dialog.nodes().get("start"), this.context);
  }

  private List<String> choiceIds(DialogDefinition dialog) {
    return this.project(dialog).stream().map(DialogChoiceDisplayEntry::choiceId).toList();
  }
}
