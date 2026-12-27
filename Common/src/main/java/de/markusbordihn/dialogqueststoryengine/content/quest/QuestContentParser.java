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
import de.markusbordihn.dialogqueststoryengine.content.NarrativeMetadataParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.PrerequisiteMode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionParser;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;

public final class QuestContentParser {

  static final String FIELD_DISPLAY = "display";
  static final String FIELD_LOGIC = "logic";
  static final String FIELD_REWARDS = "rewards";
  static final String FIELD_ON_COMPLETE = "on_complete";
  static final String FIELD_TITLE_KEY = "title_key";
  static final String FIELD_DESCRIPTION_KEY = "description_key";
  static final String FIELD_CATEGORY = "category";
  static final String FIELD_CATEGORY_KEY = "category_key";
  static final String FIELD_ICON = "icon";
  static final String FIELD_SORT_ORDER = "sort_order";
  static final String FIELD_VISIBILITY = "visibility";
  static final String FIELD_WHEN = "when";
  static final String FIELD_PREREQUISITES = "prerequisites";
  static final String FIELD_MODE = "mode";
  static final String FIELD_QUESTS = "quests";
  static final String FIELD_RESTART_AFTER_FAILURE = "restart_after_failure";
  static final String FIELD_STEPS = "steps";
  static final String FIELD_COMPLETION_POLICY = "completion_policy";

  private QuestContentParser() {}

  public static ParseResult<QuestDefinition> parse(
      ResourceLocation id, String filePath, JsonObject jsonObject) {
    List<ContentIssue> issues = new ArrayList<>();

    Optional<Integer> schema =
        JsonFieldReader.readSchema(
            jsonObject, ContentType.QUEST, ContentType.QUEST.currentSchema(), id, filePath, issues);
    if (schema.isEmpty()) {
      return ParseResult.failure(issues);
    }

    NarrativeMetadata narrative =
        NarrativeMetadataParser.parse(jsonObject, ContentType.QUEST, id, filePath, issues);

    Optional<JsonObject> displayJson =
        JsonFieldReader.readObject(
            jsonObject, FIELD_DISPLAY, ContentType.QUEST, id, filePath, issues);
    if (displayJson.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<DisplaySection> display = parseDisplay(displayJson.get(), id, filePath, issues);
    if (display.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<JsonObject> logicJson =
        JsonFieldReader.readObject(
            jsonObject, FIELD_LOGIC, ContentType.QUEST, id, filePath, issues);
    if (logicJson.isEmpty()) {
      return ParseResult.failure(issues);
    }

    Optional<LogicSection> logic = parseLogic(logicJson.get(), id, filePath, issues);
    if (logic.isEmpty()) {
      return ParseResult.failure(issues);
    }

    ActionList onComplete =
        ActionParser.parseActionsField(
            jsonObject,
            FIELD_ON_COMPLETE,
            FIELD_ON_COMPLETE,
            ContentType.QUEST,
            id,
            filePath,
            issues);
    RewardSection rewards = QuestRewardParser.parseRewards(jsonObject, id, filePath, issues);
    if (!fitsIntoCatalogEntry(logic.get(), rewards, id, filePath, issues)) {
      return ParseResult.failure(issues);
    }

    return ParseResult.success(
        new QuestDefinition(
            id, schema.get(), narrative, display.get(), logic.get(), onComplete, rewards),
        issues);
  }

  private static boolean fitsIntoCatalogEntry(
      LogicSection logic,
      RewardSection rewards,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    boolean fits =
        checkLimit(
            logic.steps().size(),
            QuestDisplayCatalogEntry.MAXIMUM_STEPS,
            FIELD_LOGIC + "." + FIELD_STEPS,
            id,
            filePath,
            issues);
    fits &=
        checkLimit(
            logic.prerequisites().quests().size(),
            QuestDisplayCatalogEntry.MAXIMUM_PREREQUISITES,
            FIELD_LOGIC + "." + FIELD_PREREQUISITES,
            id,
            filePath,
            issues);
    fits &=
        checkLimit(
            rewards.entries().size(),
            QuestDisplayCatalogEntry.MAXIMUM_REWARD_ENTRIES,
            FIELD_REWARDS,
            id,
            filePath,
            issues);
    return fits;
  }

  private static boolean checkLimit(
      int entryCount,
      int maximumEntries,
      String fieldPath,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (entryCount <= maximumEntries) {
      return true;
    }

    issues.add(
        ContentIssue.of(
            IssueCode.TOO_MANY_ENTRIES,
            ContentType.QUEST,
            id,
            filePath,
            fieldPath,
            Map.of(
                "found", String.valueOf(entryCount), "maximum", String.valueOf(maximumEntries))));
    return false;
  }

  private static Optional<DisplaySection> parseDisplay(
      JsonObject displayJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Optional<String> titleKey =
        JsonFieldReader.readString(
            displayJson, FIELD_TITLE_KEY, ContentType.QUEST, id, filePath, issues);
    Optional<String> descriptionKey =
        JsonFieldReader.readString(
            displayJson, FIELD_DESCRIPTION_KEY, ContentType.QUEST, id, filePath, issues);

    if (titleKey.isEmpty() || descriptionKey.isEmpty()) {
      return Optional.empty();
    }

    Optional<ResourceLocation> category =
        OptionalFieldReader.resourceLocation(
            displayJson,
            FIELD_CATEGORY,
            FIELD_DISPLAY + "." + FIELD_CATEGORY,
            ContentType.QUEST,
            id,
            filePath,
            issues);
    Optional<String> categoryKey =
        OptionalFieldReader.string(
            displayJson,
            FIELD_CATEGORY_KEY,
            FIELD_DISPLAY + "." + FIELD_CATEGORY_KEY,
            ContentType.QUEST,
            id,
            filePath,
            issues);
    Optional<ResourceLocation> icon =
        OptionalFieldReader.resourceLocation(
            displayJson,
            FIELD_ICON,
            FIELD_DISPLAY + "." + FIELD_ICON,
            ContentType.QUEST,
            id,
            filePath,
            issues);
    int sortOrder =
        OptionalFieldReader.integer(
            displayJson,
            FIELD_SORT_ORDER,
            FIELD_DISPLAY + "." + FIELD_SORT_ORDER,
            ContentType.QUEST,
            id,
            filePath,
            issues);

    return Optional.of(
        new DisplaySection(
            titleKey.get(), descriptionKey.get(), category, categoryKey, icon, sortOrder));
  }

  private static Optional<LogicSection> parseLogic(
      JsonObject logicJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Map<String, RawQuestStep> steps = QuestStepParser.parseSteps(logicJson, id, filePath, issues);

    if (steps.isEmpty()) {
      issues.add(
          ContentIssue.of(IssueCode.EMPTY_STEPS, ContentType.QUEST, id, filePath, FIELD_STEPS));
    }

    if (!QuestStepParser.validateStepPrerequisites(steps, id, filePath, issues)) {
      return Optional.empty();
    }

    CompletionPolicy completionPolicy =
        OptionalFieldReader.enumValue(
                logicJson,
                FIELD_COMPLETION_POLICY,
                FIELD_LOGIC + "." + FIELD_COMPLETION_POLICY,
                CompletionPolicy.class,
                ContentType.QUEST,
                id,
                filePath,
                issues)
            .orElse(CompletionPolicy.ALL_STEPS);
    boolean restartAfterFailure =
        OptionalFieldReader.booleanValue(
            logicJson,
            FIELD_RESTART_AFTER_FAILURE,
            FIELD_LOGIC + "." + FIELD_RESTART_AFTER_FAILURE,
            true,
            ContentType.QUEST,
            id,
            filePath,
            issues);

    Optional<Condition> visibilityCondition = parseVisibility(logicJson, id, filePath, issues);
    return parsePrerequisites(logicJson, id, filePath, issues)
        .map(
            prerequisites ->
                new LogicSection(
                    visibilityCondition,
                    prerequisites,
                    steps,
                    completionPolicy,
                    restartAfterFailure));
  }

  private static Optional<QuestPrerequisites> parsePrerequisites(
      JsonObject logicJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!logicJson.has(FIELD_PREREQUISITES)) {
      return Optional.of(QuestPrerequisites.NONE);
    }

    String path = FIELD_LOGIC + "." + FIELD_PREREQUISITES;
    List<ContentIssue> prerequisiteIssues = new ArrayList<>();
    JsonObject prerequisitesJson =
        OptionalFieldReader.object(
                logicJson,
                FIELD_PREREQUISITES,
                path,
                ContentType.QUEST,
                id,
                filePath,
                prerequisiteIssues)
            .orElseGet(JsonObject::new);
    List<ResourceLocation> quests =
        parsePrerequisiteQuests(
            prerequisitesJson, path + "." + FIELD_QUESTS, id, filePath, prerequisiteIssues);
    boolean prerequisiteLost = !prerequisiteIssues.isEmpty();
    PrerequisiteMode mode =
        OptionalFieldReader.enumValue(
                prerequisitesJson,
                FIELD_MODE,
                path + "." + FIELD_MODE,
                PrerequisiteMode.class,
                ContentType.QUEST,
                id,
                filePath,
                prerequisiteIssues)
            .orElse(PrerequisiteMode.ALL);
    issues.addAll(prerequisiteIssues);
    return prerequisiteLost
        ? Optional.empty()
        : Optional.of(new QuestPrerequisites(mode, quests));
  }

  private static List<ResourceLocation> parsePrerequisiteQuests(
      JsonObject prerequisitesJson,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    List<ResourceLocation> quests = new ArrayList<>();
    for (JsonElement entry :
        OptionalFieldReader.array(
            prerequisitesJson, FIELD_QUESTS, path, ContentType.QUEST, id, filePath, issues)) {
      if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.QUEST,
                id,
                filePath,
                path,
                Map.of("expected", "string")));
        continue;
      }

      try {
        quests.add(new ResourceLocation(entry.getAsString()));
      } catch (ResourceLocationException e) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_RESOURCE_LOCATION,
                ContentType.QUEST,
                id,
                filePath,
                path,
                Map.of("value", entry.getAsString())));
      }
    }
    return quests;
  }

  private static Optional<Condition> parseVisibility(
      JsonObject logicJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!logicJson.has(FIELD_VISIBILITY)) {
      return Optional.empty();
    }

    JsonElement visibility = logicJson.get(FIELD_VISIBILITY);
    boolean usesWhen =
        visibility.isJsonObject() && visibility.getAsJsonObject().has(FIELD_WHEN);
    return Optional.of(
        ConditionParser.parseConditionsField(
            usesWhen ? visibility.getAsJsonObject() : logicJson,
            usesWhen ? FIELD_WHEN : FIELD_VISIBILITY,
            ContentType.QUEST,
            id,
            filePath,
            issues));
  }
}
