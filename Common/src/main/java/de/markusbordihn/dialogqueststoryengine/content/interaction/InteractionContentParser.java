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

package de.markusbordihn.dialogqueststoryengine.content.interaction;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.content.ConditionalCandidateParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionParser;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

public final class InteractionContentParser {

  static final String FIELD_EVENT = "event";
  static final String FIELD_BINDING = "binding";
  static final String FIELD_CONDITIONS = "conditions";
  static final String FIELD_ACTIONS = "actions";
  static final String FIELD_ONCE = "once";
  static final String FIELD_DIALOGS = "dialogs";
  static final String FIELD_DIALOG = "dialog";

  private InteractionContentParser() {}

  public static ParseResult<InteractionDefinition> parse(
      ResourceLocation id, String filePath, JsonObject jsonObject) {
    List<ContentIssue> issues = new ArrayList<>();

    Optional<Integer> schema =
        JsonFieldReader.readSchema(
            jsonObject,
            ContentType.INTERACTION,
            ContentType.INTERACTION.currentSchema(),
            id,
            filePath,
            issues);
    if (schema.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<String> eventKey =
        JsonFieldReader.readString(
            jsonObject, FIELD_EVENT, ContentType.INTERACTION, id, filePath, issues);
    if (eventKey.isEmpty()) {
      return ParseResult.failure(issues);
    }

    InteractionEventType event = InteractionEventType.fromName(eventKey.get());
    if (event == null) {
      issues.add(
          ContentIssue.of(
              IssueCode.UNKNOWN_INTERACTION_EVENT,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_EVENT,
              Map.of("value", eventKey.get())));
      return ParseResult.failure(issues);
    }

    InteractionBinding binding =
        InteractionBindingParser.parseBinding(jsonObject, id, filePath, issues);
    if (binding == null) {
      return ParseResult.failure(issues);
    }

    if (!InteractionBindingParser.bindingMatchesEvent(event, binding)) {
      issues.add(
          ContentIssue.of(
              IssueCode.BINDING_EVENT_MISMATCH,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_BINDING,
              Map.of("event", eventKey.get(), "binding", binding.kind().name())));
      return ParseResult.failure(issues);
    }

    ConditionGroup conditions =
        ConditionParser.parseConditionsField(
            jsonObject, FIELD_CONDITIONS, ContentType.INTERACTION, id, filePath, issues);

    ActionList actions = ActionList.EMPTY;
    if (jsonObject.has(FIELD_ACTIONS) && jsonObject.get(FIELD_ACTIONS).isJsonArray()) {
      actions =
          ActionParser.parseList(
              jsonObject.getAsJsonArray(FIELD_ACTIONS),
              ContentType.INTERACTION,
              id,
              filePath,
              issues);
    }

    boolean once =
        jsonObject.has(FIELD_ONCE)
            && JsonFieldReader.readBoolean(
                    jsonObject, FIELD_ONCE, ContentType.INTERACTION, id, filePath, issues)
                .orElse(false);

    return ParseResult.success(
        new InteractionDefinition(
            id,
            schema.get(),
            event,
            binding,
            conditions,
            actions,
            once,
            parseDialogs(jsonObject, id, filePath, issues)),
        issues);
  }

  private static List<DialogEntry> parseDialogs(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    List<DialogEntry> dialogs =
        ConditionalCandidateParser.parseList(
            jsonObject,
            FIELD_DIALOGS,
            FIELD_DIALOGS,
            ContentType.INTERACTION,
            id,
            filePath,
            issues,
            (entryJson, path, conditions, priority) ->
                JsonFieldReader.readResourceLocation(
                        entryJson, FIELD_DIALOG, ContentType.INTERACTION, id, filePath, issues)
                    .map(dialogId -> new DialogEntry(dialogId, conditions, priority)));
    if (!dialogs.isEmpty()
        && dialogs.stream().noneMatch(entry -> entry.conditions().isUnconditional())) {
      issues.add(
          ContentIssue.of(
              IssueCode.MISSING_DEFAULT_DIALOG,
              ContentType.INTERACTION,
              id,
              filePath,
              FIELD_DIALOGS));
    }
    return dialogs;
  }
}
