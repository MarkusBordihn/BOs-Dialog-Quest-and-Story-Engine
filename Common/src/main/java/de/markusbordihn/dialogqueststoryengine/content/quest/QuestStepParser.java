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

package de.markusbordihn.dialogqueststoryengine.content.quest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.LocalIdCheck;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.utils.DependencyGraph;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;

final class QuestStepParser {

  private static final String FIELD_DESCRIPTION_KEY = "description_key";
  private static final String FIELD_STEPS = "steps";
  private static final String FIELD_REQUIRES = "requires";
  private static final String FIELD_TYPE = "type";
  private static final List<String> AMOUNT_FIELDS = List.of("required", "amount", "count");

  private QuestStepParser() {}

  static Map<String, RawQuestStep> parseSteps(
      JsonObject logicJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Map<String, RawQuestStep> steps = new LinkedHashMap<>();

    Optional<JsonObject> stepsJson =
        OptionalFieldReader.object(
            logicJson, FIELD_STEPS, FIELD_STEPS, ContentType.QUEST, id, filePath, issues);
    if (stepsJson.isEmpty()) {
      return steps;
    }

    for (Map.Entry<String, JsonElement> stepEntry : stepsJson.get().entrySet()) {
      String stepId = stepEntry.getKey();

      if (!stepEntry.getValue().isJsonObject()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.QUEST,
                id,
                filePath,
                FIELD_STEPS + "." + stepId,
                Map.of("expected", "object")));
        continue;
      }

      JsonObject stepJson = stepEntry.getValue().getAsJsonObject();

      if (!stepJson.has(FIELD_TYPE) || !stepJson.get(FIELD_TYPE).isJsonPrimitive()) {
        issues.add(
            ContentIssue.of(
                IssueCode.MISSING_FIELD,
                ContentType.QUEST,
                id,
                filePath,
                FIELD_STEPS + "." + stepId + "." + FIELD_TYPE));
        continue;
      }

      String typeString = stepJson.get(FIELD_TYPE).getAsString();
      try {
        steps.put(
            stepId,
            new RawQuestStep(
                stepId,
                new ResourceLocation(typeString),
                parseStepDescriptionKey(stepJson, stepId, id, filePath, issues),
                parseStepRequires(stepJson, stepId, id, filePath, issues),
                stepJson));
        reportInvalidAmounts(stepJson, stepId, id, filePath, issues);
      } catch (ResourceLocationException e) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_RESOURCE_LOCATION,
                ContentType.QUEST,
                id,
                filePath,
                FIELD_STEPS + "." + stepId + "." + FIELD_TYPE,
                Map.of("value", typeString)));
      }
    }

    return steps;
  }

  private static void reportInvalidAmounts(
      JsonObject stepJson,
      String stepId,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    String type = stepJson.get(FIELD_TYPE).getAsString();
    if (!type.startsWith(Constants.MOD_NAMESPACE + ":")) {
      return;
    }

    for (String field : AMOUNT_FIELDS) {
      OptionalFieldReader.positiveInteger(
          stepJson,
          field,
          FIELD_STEPS + "." + stepId + "." + field,
          ContentType.QUEST,
          id,
          filePath,
          issues);
    }
  }

  private static Optional<String> parseStepDescriptionKey(
      JsonObject stepJson,
      String stepId,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!stepJson.has(FIELD_DESCRIPTION_KEY)) {
      return Optional.empty();
    }

    JsonElement element = stepJson.get(FIELD_DESCRIPTION_KEY);
    if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.QUEST,
              id,
              filePath,
              FIELD_STEPS + "." + stepId + "." + FIELD_DESCRIPTION_KEY,
              Map.of("expected", "string")));
      return Optional.empty();
    }

    return Optional.of(element.getAsString());
  }

  private static List<String> parseStepRequires(
      JsonObject stepJson,
      String stepId,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    List<String> requires = new ArrayList<>();
    if (!stepJson.has(FIELD_REQUIRES)) {
      return requires;
    }

    JsonElement element = stepJson.get(FIELD_REQUIRES);
    if (!element.isJsonArray()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.QUEST,
              id,
              filePath,
              FIELD_STEPS + "." + stepId + "." + FIELD_REQUIRES,
              Map.of("expected", "array")));
      return requires;
    }

    for (JsonElement entry : element.getAsJsonArray()) {
      if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) {
        requires.add(entry.getAsString());
      } else {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.QUEST,
                id,
                filePath,
                FIELD_STEPS + "." + stepId + "." + FIELD_REQUIRES,
                Map.of("expected", "string")));
      }
    }
    return requires;
  }

  static boolean validateStepPrerequisites(
      Map<String, RawQuestStep> steps,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    boolean valid = true;
    for (RawQuestStep step : steps.values()) {
      valid &= keptAllRequires(step);
      valid &=
          !LocalIdCheck.reportInvalid(
              step.id(),
              IssueSeverity.ERROR,
              FIELD_STEPS + "." + step.id(),
              ContentType.QUEST,
              id,
              filePath,
              issues);
      String path = FIELD_STEPS + "." + step.id() + "." + FIELD_REQUIRES;
      Set<String> seen = new HashSet<>();
      for (String required : step.requires()) {
        if (!seen.add(required)) {
          issues.add(
              ContentIssue.of(
                  IssueCode.DUPLICATE_STEP_PREREQUISITE,
                  ContentType.QUEST,
                  id,
                  filePath,
                  path,
                  Map.of("step", required)));
          valid = false;
        } else if (required.equals(step.id())) {
          issues.add(
              ContentIssue.of(
                  IssueCode.SELF_STEP_PREREQUISITE,
                  ContentType.QUEST,
                  id,
                  filePath,
                  path,
                  Map.of("step", required)));
          valid = false;
        } else if (!steps.containsKey(required)) {
          issues.add(
              ContentIssue.of(
                  IssueCode.UNKNOWN_STEP_PREREQUISITE,
                  ContentType.QUEST,
                  id,
                  filePath,
                  path,
                  Map.of("step", required)));
          valid = false;
        }
      }
    }

    return validateNoPrerequisiteCycle(steps, id, filePath, issues) && valid;
  }

  private static boolean keptAllRequires(RawQuestStep step) {
    JsonElement requires = step.typeSpecificJson().get(FIELD_REQUIRES);
    return requires == null
        || (requires.isJsonArray() && requires.getAsJsonArray().size() == step.requires().size());
  }

  private static boolean validateNoPrerequisiteCycle(
      Map<String, RawQuestStep> steps,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Map<String, List<String>> edges = new LinkedHashMap<>();
    for (RawQuestStep step : steps.values()) {
      edges.put(
          step.id(),
          step.requires().stream()
              .distinct()
              .filter(required -> !required.equals(step.id()) && steps.containsKey(required))
              .toList());
    }

    Set<String> cycleSteps = DependencyGraph.findCycleNodes(edges);
    if (cycleSteps.isEmpty()) {
      return true;
    }

    issues.add(
        ContentIssue.of(
            IssueCode.STEP_PREREQUISITE_CYCLE,
            ContentType.QUEST,
            id,
            filePath,
            FIELD_STEPS,
            Map.of("steps", String.join(", ", cycleSteps))));
    return false;
  }
}
