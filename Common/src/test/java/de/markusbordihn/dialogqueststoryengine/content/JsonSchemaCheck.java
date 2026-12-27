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

package de.markusbordihn.dialogqueststoryengine.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public final class JsonSchemaCheck {

  private static final String DEFINITIONS_PREFIX = "#/definitions/";
  private static final Set<String> KEYWORDS_CHECKED_ELSEWHERE_OR_INFORMATIVE =
      Set.of(
          "$schema",
          "$id",
          "title",
          "description",
          "default",
          "examples",
          "definitions",
          "properties",
          "patternProperties",
          "additionalProperties",
          "then");

  private final JsonObject root;

  private JsonSchemaCheck(JsonObject root) {
    this.root = root;
  }

  public static JsonSchemaCheck of(ContentType contentType) {
    return load(
        switch (contentType) {
          case DIALOG -> "dialog/dialog";
          case INTERACTION -> "interaction/interaction";
          case INTERACTIVE_STORY -> "story/interactive_story";
          case MARKER -> "marker/marker";
          case QUEST -> "quest/quest";
          case STORY_ENTRY -> "story/story_entry";
          case THEME -> "theme/theme";
        });
  }

  public static JsonSchemaCheck load(String name) {
    String path = "schemas/" + name + ".schema.json";
    try (InputStream stream = JsonSchemaCheck.class.getClassLoader().getResourceAsStream(path)) {
      Objects.requireNonNull(stream, "Missing resource: " + path);
      return new JsonSchemaCheck(
          JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
              .getAsJsonObject());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public JsonObject root() {
    return this.root;
  }

  public JsonObject resolve(JsonObject schema) {
    if (!schema.has("$ref")) {
      return schema;
    }

    String reference = schema.get("$ref").getAsString();
    return this.root
        .getAsJsonObject("definitions")
        .getAsJsonObject(reference.substring(DEFINITIONS_PREFIX.length()));
  }

  public List<String> violations(JsonElement instance) {
    return this.violations(this.root, instance, "");
  }

  private boolean accepts(JsonElement schema, JsonElement instance) {
    return this.violations(schema.getAsJsonObject(), instance, "").isEmpty();
  }

  private List<String> violations(JsonObject reference, JsonElement instance, String path) {
    JsonObject schema = this.resolve(reference);
    List<String> violations = new ArrayList<>();
    for (Map.Entry<String, JsonElement> keyword : schema.entrySet()) {
      JsonElement expected = keyword.getValue();
      switch (keyword.getKey()) {
        case "allOf" ->
            stream(expected)
                .forEach(
                    part ->
                        violations.addAll(
                            this.violations(part.getAsJsonObject(), instance, path)));
        case "if" -> {
          if (this.accepts(expected, instance)) {
            violations.addAll(this.violations(schema.getAsJsonObject("then"), instance, path));
          }
        }
        case "items" -> {
          if (instance.isJsonArray()) {
            for (int i = 0; i < instance.getAsJsonArray().size(); i++) {
              violations.addAll(
                  this.violations(
                      expected.getAsJsonObject(),
                      instance.getAsJsonArray().get(i),
                      path + "[" + i + "]"));
            }
          }
        }
        default -> {
          if (!KEYWORDS_CHECKED_ELSEWHERE_OR_INFORMATIVE.contains(keyword.getKey())
              && !this.satisfies(keyword.getKey(), expected, instance)) {
            violations.add(path + " violates " + keyword.getKey() + " " + expected);
          }
        }
      }
    }

    if (instance.isJsonObject()) {
      this.checkProperties(schema, instance.getAsJsonObject(), path, violations);
    }
    return violations;
  }

  private boolean satisfies(String keyword, JsonElement expected, JsonElement instance) {
    return switch (keyword) {
      case "type" -> hasType(expected, instance);
      case "const" -> expected.equals(instance);
      case "enum" -> expected.getAsJsonArray().contains(instance);
      case "pattern" ->
          !instance.isJsonPrimitive()
              || Pattern.compile(expected.getAsString()).matcher(instance.getAsString()).find();
      case "minLength" ->
          !instance.isJsonPrimitive() || instance.getAsString().length() >= expected.getAsInt();
      case "minItems" ->
          !instance.isJsonArray() || instance.getAsJsonArray().size() >= expected.getAsInt();
      case "minimum" -> !isNumber(instance) || instance.getAsDouble() >= expected.getAsDouble();
      case "maximum" -> !isNumber(instance) || instance.getAsDouble() <= expected.getAsDouble();
      case "exclusiveMinimum" ->
          !isNumber(instance) || instance.getAsDouble() > expected.getAsDouble();
      case "required" ->
          !instance.isJsonObject()
              || stream(expected)
                  .allMatch(field -> instance.getAsJsonObject().has(field.getAsString()));
      case "propertyNames" ->
          !instance.isJsonObject()
              || instance.getAsJsonObject().keySet().stream()
                  .allMatch(name -> this.accepts(expected, new JsonPrimitive(name)));
      case "not" -> !this.accepts(expected, instance);
      case "anyOf" -> stream(expected).anyMatch(option -> this.accepts(option, instance));
      case "oneOf" ->
          stream(expected).filter(option -> this.accepts(option, instance)).count() == 1;
      default -> throw new IllegalArgumentException("Unsupported keyword: " + keyword);
    };
  }

  private void checkProperties(
      JsonObject schema, JsonObject instance, String path, List<String> violations) {
    JsonObject properties = objectOrEmpty(schema, "properties");
    JsonObject patternProperties = objectOrEmpty(schema, "patternProperties");
    JsonElement additionalProperties = schema.get("additionalProperties");
    for (Map.Entry<String, JsonElement> field : instance.entrySet()) {
      String fieldPath = path + "." + field.getKey();
      List<JsonObject> fieldSchemas =
          Stream.concat(
                  properties.has(field.getKey())
                      ? Stream.of(properties.getAsJsonObject(field.getKey()))
                      : Stream.empty(),
                  patternProperties.entrySet().stream()
                      .filter(
                          entry -> Pattern.compile(entry.getKey()).matcher(field.getKey()).find())
                      .map(entry -> entry.getValue().getAsJsonObject()))
              .toList();
      if (!fieldSchemas.isEmpty()) {
        fieldSchemas.forEach(
            fieldSchema ->
                violations.addAll(this.violations(fieldSchema, field.getValue(), fieldPath)));
      } else if (additionalProperties != null && additionalProperties.isJsonObject()) {
        violations.addAll(
            this.violations(additionalProperties.getAsJsonObject(), field.getValue(), fieldPath));
      } else if (additionalProperties != null && !additionalProperties.getAsBoolean()) {
        violations.add(fieldPath + " is not declared");
      }
    }
  }

  private static boolean hasType(JsonElement expected, JsonElement instance) {
    if (expected.isJsonArray()) {
      return stream(expected).anyMatch(option -> hasType(option, instance));
    }

    return switch (expected.getAsString()) {
      case "object" -> instance.isJsonObject();
      case "array" -> instance.isJsonArray();
      case "string" -> instance.isJsonPrimitive() && instance.getAsJsonPrimitive().isString();
      case "boolean" -> instance.isJsonPrimitive() && instance.getAsJsonPrimitive().isBoolean();
      case "number" -> isNumber(instance);
      case "integer" -> isNumber(instance) && instance.getAsDouble() % 1 == 0;
      default -> throw new IllegalArgumentException("Unsupported type: " + expected);
    };
  }

  private static boolean isNumber(JsonElement element) {
    return element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber();
  }

  private static JsonObject objectOrEmpty(JsonObject schema, String keyword) {
    return schema.has(keyword) ? schema.getAsJsonObject(keyword) : new JsonObject();
  }

  private static Stream<JsonElement> stream(JsonElement array) {
    return StreamSupport.stream(array.getAsJsonArray().spliterator(), false);
  }
}
