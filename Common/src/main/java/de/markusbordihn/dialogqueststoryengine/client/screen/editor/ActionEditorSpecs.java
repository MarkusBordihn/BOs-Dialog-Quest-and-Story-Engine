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

package de.markusbordihn.dialogqueststoryengine.client.screen.editor;

import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.ActionType;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

public final class ActionEditorSpecs {

  private static final Map<ActionType, Spec> SPECS = new EnumMap<>(ActionType.class);

  static {
    SPECS.put(
        ActionType.OPEN_STORY,
        new Spec(
            EditorField.reference("field.story_id", ReferenceSource.STORY),
            EditorField.optionalText("field.theme_override", "(optional)", 200),
            (value1, value2) -> {
              ResourceLocation storyId = EditorInput.parseId(value1);
              return storyId == null
                  ? null
                  : ActionDataEntry.openStory(storyId, EditorInput.parseId(value2));
            },
            action -> asString(action.storyId()),
            action -> asString(action.themeOverrideId()),
            action -> asString(action.storyId())));

    SPECS.put(
        ActionType.OPEN_INTERACTIVE_STORY,
        single(
            EditorField.reference("field.story_id", ReferenceSource.INTERACTIVE_STORY),
            ActionDataEntry::openInteractiveStory,
            ActionDataEntry::storyId));

    SPECS.put(
        ActionType.OPEN_DIALOG,
        single(
            EditorField.reference("field.dialog_id", ReferenceSource.DIALOG),
            ActionDataEntry::openDialog,
            ActionDataEntry::dialogId));

    SPECS.put(
        ActionType.START_QUEST,
        single(
            EditorField.reference("field.quest_id", ReferenceSource.QUEST),
            ActionDataEntry::startQuest,
            ActionDataEntry::questId));

    SPECS.put(
        ActionType.COMPLETE_QUEST,
        single(
            EditorField.reference("field.quest_id", ReferenceSource.QUEST),
            ActionDataEntry::completeQuest,
            ActionDataEntry::questId));

    SPECS.put(
        ActionType.FAIL_QUEST,
        single(
            EditorField.reference("field.quest_id", ReferenceSource.QUEST),
            ActionDataEntry::failQuest,
            ActionDataEntry::questId));

    SPECS.put(
        ActionType.ADVANCE_QUEST_STEP,
        new Spec(
            EditorField.reference("field.quest_id", ReferenceSource.QUEST),
            EditorField.text("field.step_id", "step_a", 128),
            (value1, value2) -> {
              ResourceLocation questId = EditorInput.parseId(value1);
              return questId == null || value2.isBlank()
                  ? null
                  : ActionDataEntry.advanceQuestStep(questId, value2.trim());
            },
            action -> asString(action.questId()),
            ActionDataEntry::stepId,
            action -> asString(action.questId()) + " / " + action.stepId()));

    SPECS.put(
        ActionType.UNLOCK_STORY,
        single(
            EditorField.reference("field.story_id", ReferenceSource.STORY),
            ActionDataEntry::unlockStory,
            ActionDataEntry::storyId));

    SPECS.put(
        ActionType.MARK_STORY_READ,
        single(
            EditorField.reference("field.story_id", ReferenceSource.STORY),
            ActionDataEntry::markStoryRead,
            ActionDataEntry::storyId));

    SPECS.put(
        ActionType.SET_FACT,
        new Spec(
            EditorField.id("field.fact_id", "dqse:my_fact"),
            EditorField.text("field.fact_value", "true", 128),
            (value1, value2) ->
                value1.isBlank() || value2.isBlank()
                    ? null
                    : ActionDataEntry.setFact(value1.trim(), value2.trim()),
            ActionDataEntry::factKey,
            ActionDataEntry::factValue,
            action -> action.factKey() + " = " + action.factValue()));

    SPECS.put(
        ActionType.REMOVE_FACT,
        new Spec(
            EditorField.id("field.fact_id", "dqse:my_fact"),
            null,
            (value1, value2) -> value1.isBlank() ? null : ActionDataEntry.removeFact(value1.trim()),
            ActionDataEntry::factKey,
            action -> "",
            ActionDataEntry::factKey));

    SPECS.put(
        ActionType.GIVE_ITEM,
        new Spec(
            EditorField.reference("field.item_id", ReferenceSource.ITEM),
            EditorField.optionalText("field.count", "1", 8),
            (value1, value2) -> {
              ResourceLocation itemId = EditorInput.parseId(value1);
              return itemId == null
                  ? null
                  : ActionDataEntry.giveItem(
                      itemId, Math.max(1, EditorInput.parseInteger(value2, 1)));
            },
            action -> asString(action.itemId()),
            action -> String.valueOf(action.count()),
            action -> asString(action.itemId()) + " x" + action.count()));

    SPECS.put(
        ActionType.GIVE_EXPERIENCE,
        new Spec(
            EditorField.text("field.xp_amount", "100", 8),
            null,
            (value1, value2) -> {
              int amount = EditorInput.parseInteger(value1, 0);
              return amount > 0 ? ActionDataEntry.giveExperience(amount) : null;
            },
            action -> String.valueOf(action.amount()),
            action -> "",
            action -> action.amount() + " xp"));

    SPECS.put(
        ActionType.RUN_COMMAND,
        new Spec(
            EditorField.text("field.command", "/say hello", 256),
            null,
            (value1, value2) -> value1.isBlank() ? null : ActionDataEntry.runCommand(value1.trim()),
            ActionDataEntry::command,
            action -> "",
            ActionDataEntry::command));

    SPECS.put(
        ActionType.RUN_FUNCTION,
        single(
            EditorField.id("field.function_id", "dqse:my_function"),
            ActionDataEntry::runFunction,
            ActionDataEntry::functionId));

    SPECS.put(
        ActionType.SEND_MESSAGE,
        new Spec(
            EditorField.text("field.message", "Hello there!", 256),
            EditorField.optionalText("field.speaker", "(blank=system, @entity, name)", 128),
            (value1, value2) ->
                value1.isBlank() ? null : ActionDataEntry.sendMessage(value1.trim(), value2.trim()),
            ActionDataEntry::message,
            ActionDataEntry::speaker,
            action ->
                action.speaker().isBlank()
                    ? action.message()
                    : "<" + action.speaker() + "> " + action.message()));
  }

  private ActionEditorSpecs() {}

  public static Spec get(ActionType type) {
    return SPECS.get(type);
  }

  private static String asString(ResourceLocation value) {
    return value != null ? value.toString() : "";
  }

  private static Spec single(
      EditorField field,
      Function<ResourceLocation, ActionDataEntry> factory,
      Function<ActionDataEntry, ResourceLocation> reader) {
    return new Spec(
        field,
        null,
        (value1, value2) -> {
          ResourceLocation value = EditorInput.parseId(value1);
          return value == null ? null : factory.apply(value);
        },
        action -> asString(reader.apply(action)),
        action -> "",
        action -> asString(reader.apply(action)));
  }

  public record Spec(
      EditorField field1,
      EditorField field2,
      BiFunction<String, String, ActionDataEntry> build,
      Function<ActionDataEntry, String> read1,
      Function<ActionDataEntry, String> read2,
      Function<ActionDataEntry, String> summary) {}
}
