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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.logic.action.BuiltinActions;
import de.markusbordihn.dialogqueststoryengine.logic.condition.BuiltinConditions;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class InteractionContentParserTest {

  private static final Gson GSON = new Gson();
  private static final ResourceLocation TEST_ID = new ResourceLocation("test", "interaction_a");
  private static final String TEST_FILE = "test.json";

  private static final ResourceLocation EXAMPLES_ENTITY_BOUND_ID =
      new ResourceLocation("dqse_example", "entity_bound_dialog");
  private static final ResourceLocation EXAMPLES_OPEN_HELLO_ID =
      new ResourceLocation("dqse_example", "open_hello_dialog");

  @BeforeAll
  static void registerBuiltins() {
    BuiltinConditions.register();
    BuiltinActions.register();
  }

  private static JsonObject loadJson(String classpathPath) {
    try (InputStream stream =
        InteractionContentParserTest.class.getClassLoader().getResourceAsStream(classpathPath)) {
      Objects.requireNonNull(stream, "Missing test resource: " + classpathPath);
      return new Gson()
          .fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private JsonObject json(String raw) {
    return GSON.fromJson(raw, JsonObject.class);
  }

  @Test
  void parsesExampleEntityBoundDialog() {
    JsonObject input = loadJson("data/dqse_example/dqse/interactions/entity_bound_dialog.json");

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(EXAMPLES_ENTITY_BOUND_ID, "entity_bound_dialog.json", input);

    assertTrue(result.isSuccess());
    assertTrue(result.issues().isEmpty());
    assertEquals(InteractionEventType.ON_ENTITY_INTERACT, result.value().get().event());
    assertInstanceOf(InteractionBinding.EntityBinding.class, result.value().get().binding());
    assertEquals(1, result.value().get().actions().size());
  }

  @Test
  void happyPathBlock() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "block",
            "dimension": "minecraft:overworld",
            "x": 10,
            "y": 64,
            "z": -5
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertInstanceOf(InteractionBinding.BlockBinding.class, result.value().get().binding());
    InteractionBinding.BlockBinding block =
        (InteractionBinding.BlockBinding) result.value().get().binding();
    assertEquals(10, block.blockPos().getX());
    assertEquals(64, block.blockPos().getY());
    assertEquals(-5, block.blockPos().getZ());
  }

  @Test
  void areaBindingWithMinMaxParsesAndNormalizesCorners() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_area_enter",
          "binding": {
            "kind": "area",
            "dimension": "minecraft:overworld",
            "min": { "x": 120, "y": 80, "z": 120 },
            "max": { "x": 100, "y": 60, "z": 100 }
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    InteractionBinding.AreaBinding area =
        (InteractionBinding.AreaBinding) result.value().get().binding();
    assertEquals(100, area.minCorner().getX());
    assertEquals(60, area.minCorner().getY());
    assertEquals(120, area.maxCorner().getX());
    assertEquals(80, area.maxCorner().getY());
  }

  @Test
  void areaBindingWithCenterAndRadiusExpandsToBox() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_area_enter",
          "binding": {
            "kind": "area",
            "dimension": "minecraft:overworld",
            "center": { "x": 110, "y": 70, "z": 110 },
            "radius": 10
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    InteractionBinding.AreaBinding area =
        (InteractionBinding.AreaBinding) result.value().get().binding();
    assertEquals(100, area.minCorner().getX());
    assertEquals(120, area.maxCorner().getX());
    assertTrue(area.contains(new ResourceLocation("minecraft", "overworld"), area.minCorner()));
  }

  @Test
  void areaBindingWithNonPositiveRadiusFails() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_area_enter",
          "binding": {
            "kind": "area",
            "dimension": "minecraft:overworld",
            "center": { "x": 0, "y": 64, "z": 0 },
            "radius": 0
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_FIELD_TYPE));
  }

  @Test
  void itemBindingParsesRegisteredItem() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_item_use",
          "binding": {
            "kind": "item",
            "item": "minecraft:compass"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    InteractionBinding.ItemBinding item =
        (InteractionBinding.ItemBinding) result.value().get().binding();
    assertEquals(new ResourceLocation("minecraft", "compass"), item.itemId());
  }

  @Test
  void itemBindingWithUnknownItemFails() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_item_use",
          "binding": {
            "kind": "item",
            "item": "minecraft:not_a_real_item"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
  }

  @Test
  void playerBindingParsesForPlayerJoin() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_player_join",
          "binding": { "kind": "player" },
          "once": true
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertInstanceOf(InteractionBinding.PlayerBinding.class, result.value().get().binding());
    assertTrue(result.value().get().once());
  }

  @Test
  void bindingEventMismatchFails() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "area",
            "dimension": "minecraft:overworld",
            "min": { "x": 0, "y": 0, "z": 0 },
            "max": { "x": 1, "y": 1, "z": 1 }
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream()
            .anyMatch(issue -> issue.code() == IssueCode.BINDING_EVENT_MISMATCH));
  }

  @Test
  void areaEventWithEntityBindingFails() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_area_enter",
          "binding": {
            "kind": "entity",
            "target_id": "550e8400-e29b-41d4-a716-446655440000",
            "dimension": "minecraft:overworld"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream()
            .anyMatch(issue -> issue.code() == IssueCode.BINDING_EVENT_MISMATCH));
  }

  @Test
  void onceDefaultsToFalse() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "block",
            "dimension": "minecraft:overworld",
            "x": 0,
            "y": 64,
            "z": 0
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertFalse(result.value().get().once());
  }

  @Test
  void onceParsesTrue() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "block",
            "dimension": "minecraft:overworld",
            "x": 0,
            "y": 64,
            "z": 0
          },
          "once": true
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertTrue(result.value().get().once());
  }

  @Test
  void onceWithInvalidTypeReportsIssueAndDefaultsToFalse() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "block",
            "dimension": "minecraft:overworld",
            "x": 0,
            "y": 64,
            "z": 0
          },
          "once": "yes"
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertFalse(result.value().get().once());
    assertTrue(
        result.issues().stream()
            .anyMatch(issue -> issue.code() == IssueCode.INVALID_FIELD_TYPE));
  }

  @Test
  void parsesExampleOpenHelloDialog() {
    JsonObject input = loadJson("data/dqse_example/dqse/interactions/open_hello_dialog.json");

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(EXAMPLES_OPEN_HELLO_ID, "open_hello_dialog.json", input);

    assertTrue(result.isSuccess());
    assertTrue(result.issues().isEmpty());
    assertEquals(InteractionEventType.ON_ENTITY_INTERACT, result.value().get().event());
    assertInstanceOf(InteractionBinding.UnboundBinding.class, result.value().get().binding());
    assertEquals(1, result.value().get().actions().size());
  }

  @Test
  void unknownEvent() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_magic_spell"
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream()
            .anyMatch(issue -> issue.code() == IssueCode.UNKNOWN_INTERACTION_EVENT));
  }

  @Test
  void invalidUuid() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_entity_interact",
          "binding": {
            "kind": "entity",
            "target_id": "not-a-uuid",
            "dimension": "minecraft:overworld"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_UUID));
  }

  @Test
  void unknownBindingKind() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_entity_interact",
          "binding": {
            "kind": "spaceship"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.UNKNOWN_BINDING_KIND));
  }

  @Test
  void conditionsAndActionsPreserved() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_entity_interact",
          "conditions": [
            { "type": "is_daytime" }
          ],
          "actions": [
            { "type": "dialog.open", "dialog": "test:hello" }
          ]
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertTrue(result.isSuccess());
    assertEquals(1, result.value().get().conditions().members().size());
    assertFalse(result.value().get().actions().isEmpty());
  }

  @Test
  void invalidBlockPos() {
    JsonObject input =
        this.json(
            """
        {
          "schema": 1,
          "event": "on_block_interact",
          "binding": {
            "kind": "block",
            "dimension": "minecraft:overworld"
          }
        }
        """);

    ParseResult<InteractionDefinition> result =
        InteractionContentParser.parse(TEST_ID, TEST_FILE, input);

    assertFalse(result.isSuccess());
    assertTrue(
        result.issues().stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_BLOCK_POS));
  }
}
