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

package de.markusbordihn.dialogqueststoryengine.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionalCandidate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public final class ConditionalCandidateParser {

  private static final String FIELD_CONDITIONS = "conditions";
  private static final String FIELD_PRIORITY = "priority";

  private ConditionalCandidateParser() {}

  public static <T extends ConditionalCandidate> List<T> parseList(
      JsonObject owner,
      String field,
      String listPath,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues,
      CandidateFactory<T> candidateFactory) {
    if (!owner.has(field)) {
      return List.of();
    }

    if (!owner.get(field).isJsonArray()) {
      reportInvalidType("array", listPath, contentType, id, filePath, issues);
      return List.of();
    }

    List<PlacedCandidate<T>> candidates = new ArrayList<>();
    Set<Integer> explicitPriorities = new HashSet<>();
    JsonArray array = owner.getAsJsonArray(field);
    for (int i = 0; i < array.size(); i++) {
      String path = listPath + "[" + i + "]";
      JsonElement element = array.get(i);
      if (!element.isJsonObject()) {
        reportInvalidType("object", path, contentType, id, filePath, issues);
        continue;
      }

      JsonObject json = element.getAsJsonObject();
      ConditionGroup conditions =
          ConditionParser.parseConditionsField(
              json, FIELD_CONDITIONS, contentType, id, filePath, issues);
      String priorityPath = path + "." + FIELD_PRIORITY;
      int priority =
          OptionalFieldReader.integer(
              json, FIELD_PRIORITY, priorityPath, contentType, id, filePath, issues);
      if (json.has(FIELD_PRIORITY) && !explicitPriorities.add(priority)) {
        issues.add(
            ContentIssue.of(
                IssueCode.DUPLICATE_PRIORITY,
                contentType,
                id,
                filePath,
                priorityPath,
                Map.of("priority", String.valueOf(priority))));
      }

      candidateFactory
          .create(json, path, conditions, priority)
          .ifPresent(candidate -> candidates.add(new PlacedCandidate<>(path, candidate)));
    }

    reportShadowedCandidates(candidates, contentType, id, filePath, issues);
    return candidates.stream().map(PlacedCandidate::candidate).toList();
  }

  private static <T extends ConditionalCandidate> void reportShadowedCandidates(
      List<PlacedCandidate<T>> candidates,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    List<PlacedCandidate<T>> orderedCandidates =
        candidates.stream()
            .sorted(
                Comparator.comparing(
                    PlacedCandidate::candidate, ConditionalCandidate.EVALUATION_ORDER))
            .toList();
    boolean shadowed = false;
    for (PlacedCandidate<T> placed : orderedCandidates) {
      if (shadowed) {
        issues.add(
            ContentIssue.of(
                IssueCode.UNREACHABLE_CANDIDATE, contentType, id, filePath, placed.path()));
      }
      shadowed |= placed.candidate().conditions().isUnconditional();
    }
  }

  private static void reportInvalidType(
      String expected,
      String path,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    issues.add(
        ContentIssue.of(
            IssueCode.INVALID_FIELD_TYPE,
            contentType,
            id,
            filePath,
            path,
            Map.of("expected", expected)));
  }

  @FunctionalInterface
  public interface CandidateFactory<T extends ConditionalCandidate> {

    Optional<T> create(JsonObject json, String path, ConditionGroup conditions, int priority);
  }

  private record PlacedCandidate<T extends ConditionalCandidate>(String path, T candidate) {}
}
