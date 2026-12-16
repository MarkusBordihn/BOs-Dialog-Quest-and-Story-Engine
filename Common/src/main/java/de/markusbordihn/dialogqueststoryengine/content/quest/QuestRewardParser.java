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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardClaimMode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardEntry;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import de.markusbordihn.dialogqueststoryengine.registry.RewardHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class QuestRewardParser {

  private static final String FIELD_REWARDS = "rewards";
  private static final String FIELD_TITLE_KEY = "title_key";
  private static final String FIELD_DESCRIPTION_KEY = "description_key";
  private static final String FIELD_TYPE = "type";
  private static final String FIELD_CLAIM_MODE = "claim_mode";
  private static final String FIELD_ENTRIES = "entries";

  private QuestRewardParser() {}

  static RewardSection parseRewards(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    if (!jsonObject.has(FIELD_REWARDS)) {
      return RewardSection.EMPTY;
    }

    if (!jsonObject.get(FIELD_REWARDS).isJsonObject()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              ContentType.QUEST,
              id,
              filePath,
              FIELD_REWARDS,
              Map.of("expected", "object")));
      return RewardSection.EMPTY;
    }

    JsonObject rewardsJson = jsonObject.getAsJsonObject(FIELD_REWARDS);
    RewardClaimMode claimMode = RewardClaimMode.AUTOMATIC;
    if (rewardsJson.has(FIELD_CLAIM_MODE) && rewardsJson.get(FIELD_CLAIM_MODE).isJsonPrimitive()) {
      claimMode =
          RewardClaimMode.fromKey(rewardsJson.get(FIELD_CLAIM_MODE).getAsString())
              .orElse(RewardClaimMode.AUTOMATIC);
    }

    Optional<String> titleKey =
        OptionalFieldReader.string(
            rewardsJson,
            FIELD_TITLE_KEY,
            FIELD_REWARDS + "." + FIELD_TITLE_KEY,
            ContentType.QUEST,
            id,
            filePath,
            issues);
    Optional<String> descriptionKey =
        OptionalFieldReader.string(
            rewardsJson,
            FIELD_DESCRIPTION_KEY,
            FIELD_REWARDS + "." + FIELD_DESCRIPTION_KEY,
            ContentType.QUEST,
            id,
            filePath,
            issues);

    List<RewardEntry> entries = parseRewardEntries(rewardsJson, id, filePath, issues);
    return new RewardSection(claimMode, titleKey, descriptionKey, entries);
  }

  private static List<RewardEntry> parseRewardEntries(
      JsonObject rewardsJson, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    List<RewardEntry> entries = new ArrayList<>();
    if (!rewardsJson.has(FIELD_ENTRIES) || !rewardsJson.get(FIELD_ENTRIES).isJsonArray()) {
      return entries;
    }

    JsonArray array = rewardsJson.getAsJsonArray(FIELD_ENTRIES);
    for (int i = 0; i < array.size(); i++) {
      String entryPath = FIELD_REWARDS + "." + FIELD_ENTRIES + "[" + i + "]";
      JsonElement element = array.get(i);
      if (!element.isJsonObject()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.QUEST,
                id,
                filePath,
                entryPath,
                Map.of("expected", "object")));
        continue;
      }
      parseRewardEntry(element.getAsJsonObject(), entryPath, id, filePath, issues)
          .ifPresent(entries::add);
    }
    return entries;
  }

  private static Optional<RewardEntry> parseRewardEntry(
      JsonObject entryJson,
      String entryPath,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!entryJson.has(FIELD_TYPE) || !entryJson.get(FIELD_TYPE).isJsonPrimitive()) {
      issues.add(
          ContentIssue.of(
              IssueCode.MISSING_FIELD,
              ContentType.QUEST,
              id,
              filePath,
              entryPath + "." + FIELD_TYPE));
      return Optional.empty();
    }

    String type = entryJson.get(FIELD_TYPE).getAsString();
    ResourceLocation typeId = ResourceLocation.tryParse(type);
    Optional<RewardHandler> handler =
        typeId == null ? Optional.empty() : Registries.REWARDS.get(typeId);
    if (handler.isPresent()) {
      return handler.get().parse(entryJson, entryPath, id, filePath, issues);
    }

    issues.add(
        ContentIssue.of(
            IssueCode.UNKNOWN_REWARD_TYPE,
            ContentType.QUEST,
            id,
            filePath,
            entryPath + "." + FIELD_TYPE,
            Map.of("type", type)));
    return Optional.empty();
  }
}
