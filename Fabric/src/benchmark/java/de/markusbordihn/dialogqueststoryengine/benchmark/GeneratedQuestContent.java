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

package de.markusbordihn.dialogqueststoryengine.benchmark;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

final class GeneratedQuestContent {

  static final String TOGGLED_FACT = "benchmark.fact_0";

  private static final int CHAIN_LENGTH = 10;
  private static final int UNREACHABLE_COUNT = 1_000_000;
  private static final String[] COLLECTED_ITEMS = {"oak_log", "stone", "wheat", "iron_ingot"};
  private static final String[] KILLED_ENTITIES = {"zombie", "skeleton", "spider"};

  private GeneratedQuestContent() {}

  static ResourceLocation questId(int index) {
    return new ResourceLocation("benchmark", "chapter_" + index / 100 + "/quest_" + index);
  }

  static Map<ResourceLocation, QuestDefinition> quests(int count) {
    Map<ResourceLocation, QuestDefinition> quests = new LinkedHashMap<>();
    for (int i = 0; i < count; i++) {
      ResourceLocation questId = questId(i);
      quests.put(
          questId,
          QuestContentParser.parse(
                  questId, "benchmark", JsonParser.parseString(questJson(i)).getAsJsonObject())
              .value()
              .orElseThrow());
    }
    return quests;
  }

  private static String questJson(int index) {
    String key = "quest.benchmark.quest_" + index;
    String prerequisites =
        index % CHAIN_LENGTH == 0 ? "" : "\"" + questId(index - 1) + "\"";
    return """
        {
          "schema": 1,
          "display": {
            "title_key": "%1$s.title",
            "description_key": "%1$s.description",
            "category": "benchmark:chapter_%2$d"
          },
          "logic": {
            "completion_policy": "all_steps",
            "visibility": {"when": %3$s},
            "prerequisites": {"mode": "all", "quests": [%4$s]},
            "steps": {
              "main": %5$s,
              "report": {"type": "dqse:manual", "requires": ["main"]}
            }
          },
          "rewards": {
            "claim_mode": "automatic",
            "entries": [{"type": "dqse:item", "item": "minecraft:emerald", "count": 1}]
          }
        }
        """
        .formatted(key, index / 100, visibilityJson(index), prerequisites, stepJson(index));
  }

  private static String visibilityJson(int index) {
    int position = index % 100;
    if (position % 10 == 1) {
      return """
          {"type": "dqse:fact_equals", "scope": "player", "fact": "benchmark.fact_%d", "value": true}
          """
          .formatted(position / 10);
    }
    if (position == 5) {
      return """
          {"type": "dqse:quest_state", "quest": "%s", "state": "completed"}
          """
          .formatted(questId(index - 5));
    }
    if (position == 7) {
      return "{\"type\": \"dqse:time_of_day\", \"time\": \"day\"}";
    }
    return "{\"all\": []}";
  }

  private static String stepJson(int index) {
    int position = index % 10;
    if (position < 4) {
      return "{\"type\": \"dqse:collect_item\", \"item\": \"minecraft:%s\", \"count\": %d}"
          .formatted(COLLECTED_ITEMS[position], UNREACHABLE_COUNT);
    }
    if (position < 7) {
      return "{\"type\": \"dqse:kill_entity\", \"entity\": \"minecraft:%s\", \"count\": %d}"
          .formatted(KILLED_ENTITIES[position - 4], UNREACHABLE_COUNT);
    }
    if (position < 9) {
      return "{\"type\": \"dqse:interact_entity\", \"target\": \"minecraft:villager\"}";
    }
    return """
        {"type": "dqse:location", "dimension": "minecraft:overworld",
          "x": 0, "y": -5000, "z": 0, "radius": 3}
        """;
  }
}
