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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.Conditions;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.Fields;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.ListOf;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.NamedEntries;
import de.markusbordihn.dialogqueststoryengine.content.field.FieldShape.TypedOrForeign;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionParser;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

final class ContentFields {

  static final Map<ResourceLocation, Fields> CONDITION_TYPES =
      Map.ofEntries(
          typed("fact_equals", "scope", "fact", "value"),
          typed("fact_exists", "scope", "fact"),
          typed("fact_compare", "scope", "fact", "operator", "value"),
          typed("quest_state", "quest", "state"),
          typed("quest_step_state", "quest", "step", "state"),
          typed("story_unlocked", "story"),
          typed("story_read", "story"),
          typed("has_item", "item", "count"),
          typed("permission_level", "level"),
          typed("dialog_node_visited", "dialog", "node", "visited"),
          typed("dialog_choice_selected", "dialog", "node", "choice", "selected"),
          typed("time_of_day", "time", "from", "until"),
          typed("weather", "weather"),
          typed("advancement", "advancement", "granted"),
          typed("xp_level", "min", "max"),
          typed("item_in_hand", "item", "hand"));

  static final Map<ResourceLocation, Fields> ACTION_TYPES =
      Map.ofEntries(
          typed("set_fact", "scope", "fact", "value"),
          typed("remove_fact", "scope", "fact"),
          typed("start_quest", "quest"),
          typed("complete_quest", "quest"),
          typed("fail_quest", "quest"),
          typed("advance_quest_step", "quest", "step", "amount"),
          typed("unlock_story", "story"),
          typed("mark_story_read", "story"),
          typed("open_story", "story"),
          typed("open_dialog", "dialog"),
          typed("give_item", "item", "count"),
          typed("give_experience", "amount"),
          typed("run_function", "function", "permission_level", "permission"),
          typed("run_command", "command", "permission_level", "permission"),
          typed("send_message", "message", "speaker"),
          Map.entry(
              typeId("display_title"),
              with(
                  values("type", "title", "title_key", "subtitle", "subtitle_key", "mode"),
                  Map.of("times", values("fade_in", "stay", "fade_out")))),
          typed("close_session"));

  static final Map<ResourceLocation, Fields> STEP_TYPES =
      Map.ofEntries(
          step("collect_item", "item"),
          step("kill_entity", "entity"),
          step("interact_entity", "target"),
          step("location", "dimension", "x", "y", "z", "radius"),
          step("manual"));

  static final Map<ResourceLocation, Fields> REWARD_TYPES =
      Map.ofEntries(typed("item", "item", "count"), typed("experience", "amount"));

  private static final FieldShape CONDITIONS = new Conditions(false);
  private static final FieldShape ACTIONS =
      new ListOf(
          new TypedOrForeign(
              json ->
                  FieldShape.typeOf(json)
                      .or(() -> ActionParser.shorthandType(json))
                      .map(ACTION_TYPES::get)));
  private static final Fields POSITION = values("x", "y", "z");

  private static final Map<ContentType, Fields> ROOTS =
      Map.of(
          ContentType.DIALOG, dialog(),
          ContentType.INTERACTION, interaction(),
          ContentType.INTERACTIVE_STORY, interactiveStory(),
          ContentType.MARKER, marker(),
          ContentType.QUEST, quest(),
          ContentType.STORY_ENTRY, storyEntry(),
          ContentType.THEME, theme());

  private ContentFields() {}

  static Fields of(ContentType contentType) {
    return ROOTS.get(contentType);
  }

  static boolean isConditionType(ResourceLocation typeId) {
    return Registries.CONDITIONS.contains(typeId);
  }

  static Optional<Set<String>> conditionFields(ResourceLocation typeId) {
    return Optional.ofNullable(CONDITION_TYPES.get(typeId)).map(fields -> fields.shapes().keySet());
  }

  private static Fields quest() {
    Fields prerequisites = values("mode", "quests");
    Fields logic =
        with(
            values("completion_policy", "restart_after_failure"),
            Map.of(
                "visibility", new Conditions(true),
                "prerequisites", prerequisites,
                "steps", new NamedEntries(typedBy(STEP_TYPES))));
    Fields rewards =
        with(
            values("claim_mode", "title_key", "description_key"),
            Map.of("entries", new ListOf(typedBy(REWARD_TYPES))));
    return with(
        values("schema"),
        Map.of(
            "narrative",
            values("arc", "arc_key", "arc_order", "chapter", "chapter_key", "chapter_order"),
            "display",
            values(
                "title_key", "description_key", "category", "category_key", "icon", "sort_order"),
            "logic",
            logic,
            "on_complete",
            ACTIONS,
            "rewards",
            rewards));
  }

  private static Fields dialog() {
    Fields presentation =
        values(
            "theme", "background", "portrait", "scene", "mood", "size", "height", "close_button");
    Fields variant =
        with(values("text_key", "speaker_key", "priority"), Map.of("conditions", CONDITIONS));
    Fields choice =
        with(
            values(
                "id",
                "label_key",
                "next",
                "close",
                "once",
                "fallback_next",
                "unavailable",
                "unavailable_reason_key"),
            Map.of("conditions", CONDITIONS, "actions", ACTIONS));
    Fields node =
        with(
            values("speaker_key", "text_key", "fallback_next"),
            Map.of(
                "choices", new ListOf(choice),
                "presentation", presentation,
                "conditions", CONDITIONS,
                "variants", new ListOf(variant)));
    return with(
        values("schema", "start_node", "unavailable_choices"),
        Map.of("nodes", new NamedEntries(node), "presentation", presentation));
  }

  private static Fields interaction() {
    Fields binding =
        with(
            values("kind", "target_id", "dimension", "x", "y", "z", "radius", "item"),
            Map.of("min", POSITION, "max", POSITION, "center", POSITION));
    Fields dialogCandidate =
        with(values("dialog", "priority"), Map.of("conditions", CONDITIONS));
    return with(
        values("schema", "event", "once"),
        Map.of(
            "binding", binding,
            "conditions", CONDITIONS,
            "actions", ACTIONS,
            "dialogs", new ListOf(dialogCandidate)));
  }

  private static Fields interactiveStory() {
    Fields choice =
        with(values("id", "label_key"), Map.of("conditions", CONDITIONS, "actions", ACTIONS));
    return with(
        values("schema", "display_story_id"),
        Map.of("on_open", ACTIONS, "choices", new ListOf(choice)));
  }

  private static Fields marker() {
    return with(
        values("schema", "item"),
        Map.of(
            "target",
            values("kind", "entity_id", "entity_type", "dimension", "x", "y", "z"),
            "appearance",
            with(
                values("scale", "alpha", "tint", "billboard", "spin", "bob"),
                Map.of("offset", POSITION)),
            "status",
            values("text", "text_key", "quest", "step", "color"),
            "conditions",
            CONDITIONS));
  }

  private static Fields storyEntry() {
    return with(
        values("schema", "type", "title_key", "theme"),
        Map.of("pages", new ListOf(values("text_key"))));
  }

  private static Fields theme() {
    Fields sprite =
        with(
            values(
                "texture",
                "texture_width",
                "texture_height",
                "source_width",
                "source_height",
                "u",
                "v",
                "scaling"),
            Map.of("border", values("left", "top", "right", "bottom")));
    return with(
        values(
            "schema",
            "layout",
            "logical_width",
            "logical_height",
            "min_scale",
            "max_scale",
            "anchor",
            "colors",
            "options",
            "growth",
            "max_height"),
        Map.of(
            "areas", new NamedEntries(values("x", "y", "width", "height")),
            "sprites", new NamedEntries(sprite)));
  }

  private static FieldShape typedBy(Map<ResourceLocation, Fields> fieldsByType) {
    return new TypedOrForeign(
        (JsonObject json) -> FieldShape.typeOf(json).map(fieldsByType::get));
  }

  private static Map.Entry<ResourceLocation, Fields> step(String type, String... fields) {
    return Map.entry(
        typeId(type),
        with(
            values("type", "description_key", "requires", "required", "amount", "count"),
            values(fields).shapes()));
  }

  private static Map.Entry<ResourceLocation, Fields> typed(String type, String... fields) {
    return Map.entry(typeId(type), with(values("type"), values(fields).shapes()));
  }

  private static ResourceLocation typeId(String type) {
    return new ResourceLocation(Constants.MOD_NAMESPACE, type);
  }

  private static Fields values(String... fields) {
    Map<String, FieldShape> shapes = new HashMap<>();
    for (String field : fields) {
      shapes.put(field, FieldShape.VALUE);
    }
    return new Fields(Map.copyOf(shapes));
  }

  private static Fields with(Fields fields, Map<String, ? extends FieldShape> nestedShapes) {
    Map<String, FieldShape> shapes = new HashMap<>(fields.shapes());
    shapes.putAll(nestedShapes);
    return new Fields(Map.copyOf(shapes));
  }
}
