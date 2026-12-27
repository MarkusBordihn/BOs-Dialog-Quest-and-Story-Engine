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

package de.markusbordihn.dialogqueststoryengine.content.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.content.LocalIdCheck;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionParser;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;

public final class InteractiveStoryContentParser {

  static final String FIELD_DISPLAY_STORY_ID = "display_story_id";
  static final String FIELD_ON_OPEN = "on_open";
  static final String FIELD_CHOICES = "choices";
  static final String FIELD_LABEL_KEY = "label_key";
  static final String FIELD_CONDITIONS = "conditions";
  static final String FIELD_ACTIONS = "actions";

  private InteractiveStoryContentParser() {}

  public static ParseResult<InteractiveStoryDefinition> parse(
      ResourceLocation id, String filePath, JsonObject jsonObject) {
    List<ContentIssue> issues = new ArrayList<>();

    Optional<Integer> schema =
        JsonFieldReader.readSchema(
            jsonObject,
            ContentType.INTERACTIVE_STORY,
            ContentType.INTERACTIVE_STORY.currentSchema(),
            id,
            filePath,
            issues);
    if (schema.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<String> displayString =
        JsonFieldReader.readString(
            jsonObject,
            FIELD_DISPLAY_STORY_ID,
            ContentType.INTERACTIVE_STORY,
            id,
            filePath,
            issues);
    if (displayString.isEmpty()) {
      return ParseResult.failure(issues);
    }

    ResourceLocation displayId;
    try {
      displayId = new ResourceLocation(displayString.get());
    } catch (ResourceLocationException e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_RESOURCE_LOCATION,
              ContentType.INTERACTIVE_STORY,
              id,
              filePath,
              FIELD_DISPLAY_STORY_ID,
              Map.of("value", displayString.get())));
      return ParseResult.failure(issues);
    }

    ActionList onOpen =
        ActionParser.parseActionsField(
            jsonObject,
            FIELD_ON_OPEN,
            FIELD_ON_OPEN,
            ContentType.INTERACTIVE_STORY,
            id,
            filePath,
            issues);
    JsonArray choicesJson =
        OptionalFieldReader.array(
            jsonObject,
            FIELD_CHOICES,
            FIELD_CHOICES,
            ContentType.INTERACTIVE_STORY,
            id,
            filePath,
            issues);
    List<InteractiveStoryChoice> choices = parseChoices(choicesJson, id, filePath, issues);
    return ParseResult.success(
        new InteractiveStoryDefinition(id, schema.get(), displayId, onOpen, choices), issues);
  }

  private static List<InteractiveStoryChoice> parseChoices(
      JsonArray choicesArray, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    List<InteractiveStoryChoice> choices = new ArrayList<>();

    for (int i = 0; i < choicesArray.size(); i++) {
      if (!choicesArray.get(i).isJsonObject()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.INTERACTIVE_STORY,
                id,
                filePath,
                FIELD_CHOICES + "[" + i + "]",
                Map.of("expected", "object")));
        continue;
      }

      JsonObject choiceJson = choicesArray.get(i).getAsJsonObject();

      Optional<String> choiceId =
          JsonFieldReader.readString(
              choiceJson, "id", ContentType.INTERACTIVE_STORY, id, filePath, issues);
      Optional<String> labelKey =
          JsonFieldReader.readString(
              choiceJson, FIELD_LABEL_KEY, ContentType.INTERACTIVE_STORY, id, filePath, issues);

      if (choiceId.isEmpty() || labelKey.isEmpty()) {
        continue;
      }

      LocalIdCheck.reportInvalid(
          choiceId.get(),
          IssueSeverity.WARNING,
          FIELD_CHOICES + "[" + i + "].id",
          ContentType.INTERACTIVE_STORY,
          id,
          filePath,
          issues);
      ConditionGroup conditions =
          ConditionParser.parseConditionsField(
              choiceJson, FIELD_CONDITIONS, ContentType.INTERACTIVE_STORY, id, filePath, issues);

      ActionList actions =
          ActionParser.parseActionsField(
              choiceJson,
              FIELD_ACTIONS,
              FIELD_CHOICES + "[" + i + "]." + FIELD_ACTIONS,
              ContentType.INTERACTIVE_STORY,
              id,
              filePath,
              issues);

      choices.add(new InteractiveStoryChoice(choiceId.get(), labelKey.get(), conditions, actions));
    }

    LocalIdCheck.reportDuplicates(
        choices.stream().map(InteractiveStoryChoice::id).toList(),
        FIELD_CHOICES,
        ContentType.INTERACTIVE_STORY,
        id,
        filePath,
        issues);
    return choices;
  }
}
