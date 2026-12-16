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

package de.markusbordihn.dialogqueststoryengine.content.marker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.logic.condition.BuiltinConditions;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MarkerContentParserTest {

  private static final Gson GSON = new Gson();
  private static final ResourceLocation TEST_ID = new ResourceLocation("test", "marker_a");
  private static final String TEST_FILE = "marker_a.json";

  @BeforeAll
  static void registerBuiltins() {
    BuiltinConditions.register();
  }

  private JsonObject json(String raw) {
    return GSON.fromJson(raw, JsonObject.class);
  }

  @Test
  void parsesEntityMarkerWithDefaults() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:writable_book",
                  "target": {
                    "kind": "entity",
                    "entity_id": "550e8400-e29b-41d4-a716-446655440000"
                  }
                }
                """));

    assertTrue(result.isSuccess());
    MarkerDefinition definition = result.value().get();
    assertEquals(new ResourceLocation("minecraft", "writable_book"), definition.itemId());
    assertInstanceOf(MarkerTarget.EntityTarget.class, definition.target());
    assertEquals(MarkerAppearance.DEFAULT, definition.appearance());
    assertTrue(definition.statusText().isEmpty());
    assertEquals(MarkerSource.DATAPACK, definition.source());
  }

  @Test
  void parsesFullAppearanceAndStatus() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:dirt",
                  "target": { "kind": "entity_type", "entity_type": "minecraft:villager" },
                  "appearance": {
                    "offset": { "y": 0.9 },
                    "scale": 0.6,
                    "alpha": 0.5,
                    "tint": "#35E0D5",
                    "billboard": true,
                    "spin": true,
                    "bob": false
                  },
                  "status": {
                    "text": "wants {current} of {required} sheep",
                    "quest": "test:villager_quest",
                    "step": "collect",
                    "color": "#FFFF55"
                  },
                  "conditions": [
                    {
                      "type": "dqse:quest_state",
                      "quest": "test:villager_quest",
                      "state": "active"
                    }
                  ]
                }
                """));

    assertTrue(result.isSuccess(), () -> "Issues: " + result.issues());
    MarkerDefinition definition = result.value().get();
    assertEquals(0.9f, definition.appearance().offsetY());
    assertEquals(0.6f, definition.appearance().scale());
    assertEquals(0.5f, definition.appearance().alpha());
    assertEquals(0xFF35E0D5, definition.appearance().tintColor());
    assertTrue(definition.appearance().spin());
    assertFalse(definition.appearance().bob());
    assertTrue(definition.statusText().isPresent());
    assertTrue(definition.statusText().get().literal());
    assertEquals(
        new ResourceLocation("test", "villager_quest"),
        definition.statusText().get().questId().orElse(null));
    assertEquals(0xFFFFFF55, definition.statusText().get().color());
  }

  @Test
  void parsesBlockTarget() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:chest",
                  "target": {
                    "kind": "block",
                    "dimension": "minecraft:overworld",
                    "x": 10, "y": 64, "z": -5
                  }
                }
                """));

    assertTrue(result.isSuccess());
    MarkerTarget.BlockTarget target = (MarkerTarget.BlockTarget) result.value().get().target();
    assertEquals(10, target.blockPos().getX());
    assertEquals(new ResourceLocation("minecraft", "overworld"), target.dimension());
  }

  @Test
  void reportsInvalidColor() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:dirt",
                  "target": { "kind": "entity_type", "entity_type": "minecraft:villager" },
                  "appearance": { "tint": "blue" }
                }
                """));

    assertFalse(result.isSuccess());
    assertTrue(result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_COLOR));
  }

  @Test
  void reportsUnknownItem() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:not_a_real_item",
                  "target": { "kind": "entity_type", "entity_type": "minecraft:villager" }
                }
                """));

    assertFalse(result.isSuccess());
  }

  @Test
  void reportsUnknownTargetKind() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:dirt",
                  "target": { "kind": "biome" }
                }
                """));

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_FIELD_TYPE));
  }

  @Test
  void reportsAlphaOutOfRange() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:dirt",
                  "target": { "kind": "entity_type", "entity_type": "minecraft:villager" },
                  "appearance": { "alpha": 1.5 }
                }
                """));

    assertFalse(result.isSuccess());
  }

  @Test
  void reportsStatusTextConflict() {
    ParseResult<MarkerDefinition> result =
        MarkerContentParser.parse(
            TEST_ID,
            TEST_FILE,
            this.json(
                """
                {
                  "schema": 1,
                  "item": "minecraft:dirt",
                  "target": { "kind": "entity_type", "entity_type": "minecraft:villager" },
                  "status": { "text": "a", "text_key": "b.c" }
                }
                """));

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream()
            .anyMatch(issue -> issue.code() == IssueCode.LOCALIZED_TEXT_CONFLICT));
  }
}
