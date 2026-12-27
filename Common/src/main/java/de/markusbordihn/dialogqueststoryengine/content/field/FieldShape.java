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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

@FunctionalInterface
interface FieldShape {

  FieldShape VALUE = (element, path, report) -> true;

  String FIELD_TYPE = "type";
  String FIELD_CONDITIONS = "conditions";
  String FIELD_WHEN = "when";
  Set<String> RESTRICTING_FIELDS =
      Set.of(
          FIELD_CONDITIONS,
          FIELD_WHEN,
          "visibility",
          "prerequisites",
          "quests",
          "requires",
          "once");

  boolean keepsOrLocksRestrictions(JsonElement element, String path, UnknownFieldReport report);

  static boolean isNote(String field) {
    return field.startsWith("_") || field.startsWith("$");
  }

  static String pathOf(String parentPath, String field) {
    return parentPath.isEmpty() ? field : parentPath + "." + field;
  }

  static Optional<ResourceLocation> typeOf(JsonObject json) {
    return json.has(FIELD_TYPE) && json.get(FIELD_TYPE).isJsonPrimitive()
        ? Optional.ofNullable(ResourceLocation.tryParse(json.get(FIELD_TYPE).getAsString()))
        : Optional.empty();
  }

  record Fields(Map<String, FieldShape> shapes) implements FieldShape {

    @Override
    public boolean keepsOrLocksRestrictions(
        JsonElement element, String path, UnknownFieldReport report) {
      if (!element.isJsonObject()) {
        return true;
      }

      JsonObject json = element.getAsJsonObject();
      boolean restricted = true;
      for (String field : List.copyOf(json.keySet())) {
        String fieldPath = pathOf(path, field);
        FieldShape shape = this.shapes.get(field);
        if (shape != null) {
          restricted &=
              shape.keepsOrLocksRestrictions(json.get(field), fieldPath, report)
                  || this.lock(json, field);
        } else if (!isNote(field)) {
          restricted &= this.reportUnknownField(json, field, fieldPath, report);
        }
      }
      return restricted;
    }

    private boolean reportUnknownField(
        JsonObject json, String field, String fieldPath, UnknownFieldReport report) {
      JsonElement value = json.get(field);
      Optional<String> suggestion =
          this.closestRestrictingField(field, value)
              .or(() -> SimilarFieldNames.closest(field, this.shapes.keySet()));
      boolean restrictionLost =
          Conditions.isConditionLike(value)
              || suggestion
                  .filter(RESTRICTING_FIELDS::contains)
                  .filter(
                      knownField ->
                          !value.isJsonPrimitive()
                              || SimilarFieldNames.isMisspelling(field, knownField))
                  .isPresent();
      report.add(
          restrictionLost ? IssueSeverity.ERROR : IssueSeverity.WARNING,
          fieldPath,
          field,
          suggestion);
      return !restrictionLost || this.lock(json, suggestion.orElse(FIELD_CONDITIONS));
    }

    private Optional<String> closestRestrictingField(String field, JsonElement value) {
      if (value.isJsonPrimitive()) {
        return Optional.empty();
      }

      return SimilarFieldNames.closest(
          field, this.shapes.keySet().stream().filter(RESTRICTING_FIELDS::contains).toList());
    }

    private boolean lock(JsonObject json, String affectedField) {
      String conditionField =
          this.shapes.get(affectedField) instanceof Conditions ? affectedField : FIELD_CONDITIONS;
      if (!(this.shapes.get(conditionField) instanceof Conditions)) {
        return false;
      }

      json.add(conditionField, Conditions.neverTrue());
      return true;
    }
  }

  record NamedEntries(FieldShape entryShape) implements FieldShape {

    @Override
    public boolean keepsOrLocksRestrictions(
        JsonElement element, String path, UnknownFieldReport report) {
      if (!element.isJsonObject()) {
        return true;
      }

      boolean restricted = true;
      for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
        restricted &=
            this.entryShape.keepsOrLocksRestrictions(
                entry.getValue(), pathOf(path, entry.getKey()), report);
      }
      return restricted;
    }
  }

  record ListOf(FieldShape elementShape) implements FieldShape {

    @Override
    public boolean keepsOrLocksRestrictions(
        JsonElement element, String path, UnknownFieldReport report) {
      if (!element.isJsonArray()) {
        return true;
      }

      JsonArray array = element.getAsJsonArray();
      boolean restricted = true;
      for (int i = 0; i < array.size(); i++) {
        restricted &=
            this.elementShape.keepsOrLocksRestrictions(array.get(i), path + "[" + i + "]", report);
      }
      return restricted;
    }
  }

  record TypedOrForeign(Function<JsonObject, Optional<Fields>> ownFields) implements FieldShape {

    @Override
    public boolean keepsOrLocksRestrictions(
        JsonElement element, String path, UnknownFieldReport report) {
      return !element.isJsonObject()
          || this.ownFields
              .apply(element.getAsJsonObject())
              .map(fields -> fields.keepsOrLocksRestrictions(element, path, report))
              .orElse(true);
    }
  }

  record Conditions(boolean acceptsWhen) implements FieldShape {

    private static final String GROUP_ALL = "all";
    private static final String GROUP_ANY = "any";
    private static final Fields WHEN = new Fields(Map.of(FIELD_WHEN, new Conditions(false)));

    static JsonObject neverTrue() {
      JsonObject emptyAnyGroup = new JsonObject();
      emptyAnyGroup.add(GROUP_ANY, new JsonArray());
      return emptyAnyGroup;
    }

    static boolean isConditionLike(JsonElement element) {
      if (element.isJsonArray()) {
        for (JsonElement member : element.getAsJsonArray()) {
          if (member.isJsonObject() && isConditionLike(member)) {
            return true;
          }
        }
        return false;
      }

      return element.isJsonObject()
          && (groupOf(element.getAsJsonObject()).isPresent()
              || typeOf(element.getAsJsonObject())
                  .filter(ContentFields::isConditionType)
                  .isPresent());
    }

    private static Optional<String> groupOf(JsonObject json) {
      return Stream.of(GROUP_ALL, GROUP_ANY)
          .filter(group -> json.has(group) && json.get(group).isJsonArray())
          .findFirst();
    }

    private static boolean hasOnlyKnownFields(
        JsonObject json, Set<String> knownFields, String path, UnknownFieldReport report) {
      boolean onlyKnownFields = true;
      for (String field : json.keySet()) {
        if (!knownFields.contains(field) && !isNote(field)) {
          report.add(
              IssueSeverity.ERROR,
              pathOf(path, field),
              field,
              SimilarFieldNames.closest(field, knownFields));
          onlyKnownFields = false;
        }
      }
      return onlyKnownFields;
    }

    @Override
    public boolean keepsOrLocksRestrictions(
        JsonElement element, String path, UnknownFieldReport report) {
      if (element.isJsonArray()) {
        return new ListOf(new Conditions(false)).keepsOrLocksRestrictions(element, path, report);
      }

      if (!element.isJsonObject()) {
        return true;
      }

      JsonObject json = element.getAsJsonObject();
      Optional<String> group = groupOf(json);
      if (this.acceptsWhen && group.isEmpty() && !json.has(FIELD_TYPE)) {
        return WHEN.keepsOrLocksRestrictions(json, path, report);
      }

      if (group.isPresent()) {
        String operator = group.get();
        boolean membersRestricted =
            this.keepsOrLocksRestrictions(json.get(operator), pathOf(path, operator), report);
        return hasOnlyKnownFields(json, Set.of(operator), path, report) && membersRestricted;
      }

      return typeOf(json)
          .flatMap(ContentFields::conditionFields)
          .map(knownFields -> hasOnlyKnownFields(json, knownFields, path, report))
          .orElse(true);
    }
  }
}
