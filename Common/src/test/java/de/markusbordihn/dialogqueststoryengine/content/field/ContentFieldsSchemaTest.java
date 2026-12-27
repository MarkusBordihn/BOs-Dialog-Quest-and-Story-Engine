/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.content.field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.content.JsonSchemaCheck;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.Conditions;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.Fields;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.ListOf;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.NamedEntries;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.TypedOrForeign;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionParser;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("The schemas declare exactly the fields the game accepts")
class ContentFieldsSchemaTest {

  private static final String NAME_PATTERN_START = "^([_$].*|";
  private static final Map<String, Map<ResourceLocation, Fields>> TYPES_BY_DEFINITION =
      Map.of(
          "condition", ContentFields.CONDITION_TYPES,
          "action", ContentFields.ACTION_TYPES,
          "step", ContentFields.STEP_TYPES,
          "reward", ContentFields.REWARD_TYPES);

  @ParameterizedTest
  @EnumSource
  void schemaMatchesTheKnownFields(ContentType contentType) {
    JsonSchemaCheck schema = JsonSchemaCheck.of(contentType);
    assertFields(ContentFields.of(contentType), schema.root(), schema, contentType.name());

    if (!schema.root().has("definitions")) {
      return;
    }

    JsonObject definitions = schema.root().getAsJsonObject("definitions");
    TYPES_BY_DEFINITION.forEach(
        (definition, types) -> {
          if (definitions.has(definition)) {
            assertTypes(types, definitions.getAsJsonObject(definition), schema, definition);
          }
        });
    if (definitions.has("action")) {
      assertShorthands(definitions.getAsJsonObject("action"));
    }
  }

  private static void assertFields(
      Fields fields, JsonObject declaration, JsonSchemaCheck schema, String path) {
    JsonObject properties = declaration.getAsJsonObject("properties");
    Set<String> declared = new HashSet<>(properties.keySet());
    declared.remove("$schema");
    assertEquals(fields.shapes().keySet(), declared, path);
    assertFalse(declaration.get("additionalProperties").getAsBoolean(), path);
    assertTrue(declaration.getAsJsonObject("patternProperties").has("^[_$]"), path);
    fields
        .shapes()
        .forEach(
            (field, shape) ->
                assertShape(
                    shape, properties.getAsJsonObject(field), schema, path + "." + field));
  }

  private static void assertShape(
      FieldShape shape, JsonObject reference, JsonSchemaCheck schema, String path) {
    JsonObject declaration = schema.resolve(reference);
    if (shape instanceof Fields fields) {
      assertFields(fields, objectForm(declaration), schema, path);
    } else if (shape instanceof ListOf list) {
      assertShape(list.elementShape(), declaration.getAsJsonObject("items"), schema, path + "[]");
    } else if (shape instanceof NamedEntries entries) {
      JsonElement entryDeclaration =
          declaration.get("additionalProperties").isJsonObject()
              ? declaration.get("additionalProperties")
              : declaration.getAsJsonObject("patternProperties").get("^[a-z0-9_]+$");
      assertShape(entries.entryShape(), entryDeclaration.getAsJsonObject(), schema, path + ".*");
    } else if (shape instanceof TypedOrForeign) {
      assertTrue(
          List.of("#/definitions/action", "#/definitions/step", "#/definitions/reward")
              .contains(reference.get("$ref").getAsString()),
          path);
    } else if (shape instanceof Conditions) {
      assertTrue(reference.toString().contains("#/definitions/conditions"), path);
    }
  }

  private static JsonObject objectForm(JsonObject declaration) {
    if (!declaration.has("oneOf")) {
      return declaration;
    }

    for (JsonElement option : declaration.getAsJsonArray("oneOf")) {
      if (option.getAsJsonObject().has("properties")) {
        return option.getAsJsonObject();
      }
    }
    throw new AssertionError("No object form in " + declaration);
  }

  private static void assertTypes(
      Map<ResourceLocation, Fields> types,
      JsonObject declaration,
      JsonSchemaCheck schema,
      String definition) {
    Map<ResourceLocation, JsonObject> declaredTypes = new HashMap<>();
    for (JsonElement rule : declaration.getAsJsonArray("allOf")) {
      String type =
          rule.getAsJsonObject()
              .getAsJsonObject("if")
              .getAsJsonObject("properties")
              .getAsJsonObject("type")
              .get("const")
              .getAsString();
      declaredTypes.put(
          new ResourceLocation(type), rule.getAsJsonObject().getAsJsonObject("then"));
    }

    assertEquals(types.keySet(), declaredTypes.keySet(), definition);
    types.forEach(
        (type, fields) -> {
          JsonObject rule = declaredTypes.get(type);
          assertEquals(fields.shapes().keySet(), namesIn(rule), type.toString());
          fields
              .shapes()
              .forEach(
                  (field, shape) -> {
                    if (shape instanceof Fields nestedFields) {
                      assertFields(
                          nestedFields,
                          rule.getAsJsonObject("properties").getAsJsonObject(field),
                          schema,
                          type + "." + field);
                    }
                  });
        });
  }

  private static void assertShorthands(JsonObject action) {
    for (JsonElement option : action.getAsJsonArray("anyOf")) {
      String requiredField =
          option.getAsJsonObject().getAsJsonArray("required").get(0).getAsString();
      if (requiredField.equals("type")) {
        continue;
      }

      JsonObject shorthand = new JsonObject();
      shorthand.addProperty(requiredField, "");
      Set<String> expected =
          new HashSet<>(
              ContentFields.ACTION_TYPES
                  .get(ActionParser.shorthandType(shorthand).orElseThrow())
                  .shapes()
                  .keySet());
      expected.remove("type");
      assertEquals(expected, namesIn(option.getAsJsonObject()), requiredField);
    }
  }

  private static Set<String> namesIn(JsonObject rule) {
    String pattern = rule.getAsJsonObject("propertyNames").get("pattern").getAsString();
    assertTrue(pattern.startsWith(NAME_PATTERN_START) && pattern.endsWith(")$"), pattern);
    return Set.of(
        pattern.substring(NAME_PATTERN_START.length(), pattern.length() - 2).split("\\|"));
  }
}
