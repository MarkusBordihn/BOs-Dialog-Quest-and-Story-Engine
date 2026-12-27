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

package de.markusbordihn.dialogqueststoryengine.data.issue;

public enum IssueCode {
  CONTENT_PARSE_FAILED(IssueSeverity.ERROR, "Content file could not be parsed safely"),
  DUPLICATE_ID(IssueSeverity.ERROR, "ID is used more than once, only the first entry is used"),
  DUPLICATE_NODE_ID(IssueSeverity.ERROR, "Duplicate dialog node id within the same file"),
  EMPTY_CHOICES(IssueSeverity.WARNING, "Dialog node has no choices (terminal node)"),
  EMPTY_PAGES(IssueSeverity.ERROR, "Story entry must have at least one page"),
  EMPTY_STEPS(IssueSeverity.WARNING, "Quest has no steps defined"),
  TOO_MANY_ENTRIES(IssueSeverity.ERROR, "List has more entries than the client can receive"),
  INVALID_BLOCK_POS(
      IssueSeverity.ERROR, "Block position object is missing x/y/z or has non-integer values"),
  INVALID_FIELD_TYPE(IssueSeverity.ERROR, "Field has an unexpected type"),
  INVALID_ID(
      IssueSeverity.ERROR, "Node, choice or step ID may only use a-z, 0-9, '_', '.' and '-'"),
  INVALID_RESOURCE_LOCATION(IssueSeverity.ERROR, "Value is not a valid ResourceLocation"),
  INVALID_UUID(IssueSeverity.ERROR, "Value is not a valid UUID"),
  JSON_PARSE_FAILED(IssueSeverity.ERROR, "JSON could not be parsed"),
  MISSING_DIALOG_NODE(
      IssueSeverity.ERROR, "Dialog references a node that does not exist"),
  MISSING_FIELD(IssueSeverity.ERROR, "Required field is missing"),
  MISSING_SCHEMA(IssueSeverity.ERROR, "Missing required 'schema' field"),
  MISSING_START_NODE(
      IssueSeverity.ERROR, "Dialog start_node references a node that does not exist"),
  MISSING_THEME_REFERENCE(
      IssueSeverity.WARNING, "Referenced theme does not exist in any loaded registry"),
  CIRCULAR_DIALOG_FLOW(
      IssueSeverity.WARNING, "Dialog graph contains a cycle reachable from start_node"),
  UNREACHABLE_DIALOG_NODE(IssueSeverity.WARNING, "Dialog node has no path from start_node"),
  MISSING_DIALOG_FALLBACK(
      IssueSeverity.WARNING, "Conditional dialog node can be entered without a fallback_next"),
  UNREACHABLE_CANDIDATE(
      IssueSeverity.WARNING, "Entry is never used because an unconditional entry comes first"),
  DUPLICATE_PRIORITY(
      IssueSeverity.WARNING, "Same priority is used more than once, list order decides"),
  MISSING_DEFAULT_DIALOG(
      IssueSeverity.WARNING, "Dialog list has no unconditional entry, so nothing may open"),
  MEMORY_FACT_COLLISION(
      IssueSeverity.ERROR, "Dialog memory key collides with another dialog - dialog skipped"),
  UNKNOWN_DIALOG_REFERENCE(IssueSeverity.ERROR, "Referenced dialog does not exist"),
  UNKNOWN_DIALOG_NODE_REFERENCE(
      IssueSeverity.ERROR, "Referenced node does not exist in the referenced dialog"),
  UNKNOWN_DIALOG_CHOICE_REFERENCE(
      IssueSeverity.ERROR, "Referenced choice does not exist in the referenced dialog node"),
  DIALOG_CHOICE_NOT_REMEMBERED(
      IssueSeverity.WARNING, "Referenced choice is not 'once', so its selection is never stored"),
  UNKNOWN_ADVANCEMENT_REFERENCE(IssueSeverity.ERROR, "Referenced advancement does not exist"),
  UNKNOWN_FIELD(
      IssueSeverity.WARNING,
      "Field is not known and ignored - content stays locked if it was meant as a condition"),
  UNSUPPORTED_FACT_SCOPE(
      IssueSeverity.ERROR, "Fact scope is not supported, facts are only stored per player"),
  UNKNOWN_BINDING_KIND(IssueSeverity.ERROR, "Unknown interaction binding kind"),
  BINDING_EVENT_MISMATCH(IssueSeverity.ERROR, "Interaction event and binding kind do not match"),
  INVALID_COLOR(IssueSeverity.ERROR, "Invalid color value, expected #RRGGBB or #AARRGGBB"),
  UNKNOWN_QUEST_REFERENCE(IssueSeverity.ERROR, "Referenced quest does not exist"),
  UNKNOWN_QUEST_STEP_REFERENCE(
      IssueSeverity.ERROR, "Referenced quest step does not exist in the referenced quest"),
  UNKNOWN_STORY_REFERENCE(IssueSeverity.ERROR, "Referenced interactive story does not exist"),
  QUEST_NOT_REACHABLE(
      IssueSeverity.WARNING, "No data pack content starts this quest (command-only start)"),
  QUEST_NOT_COMPLETABLE(
      IssueSeverity.WARNING, "Quest chain simulation could not complete this quest"),
  UNKNOWN_INTERACTION_EVENT(IssueSeverity.ERROR, "Unknown interaction event type"),
  COMMAND_ACTION_DISABLED(
      IssueSeverity.WARNING, "Command or function action is blocked by the security config"),
  UNKNOWN_ACTION_TYPE(IssueSeverity.ERROR, "Action type is not registered - action skipped"),
  AMBIGUOUS_ACTION_TYPE(
      IssueSeverity.ERROR,
      "Action shorthand matches more than one action type - use explicit type"),
  CHOICE_NEXT_CLOSE_CONFLICT(
      IssueSeverity.ERROR, "Dialog choice 'next' and 'close' are mutually exclusive"),
  UNKNOWN_CONDITION_TYPE(
      IssueSeverity.ERROR, "Condition type is not registered - evaluates to false"),
  UNKNOWN_STEP_TYPE(
      IssueSeverity.WARNING, "Quest step type is not registered - step only progresses manually"),
  UNKNOWN_STEP_PREREQUISITE(
      IssueSeverity.ERROR, "Step requires references a step that does not exist"),
  SELF_STEP_PREREQUISITE(IssueSeverity.ERROR, "Step requires itself"),
  DUPLICATE_STEP_PREREQUISITE(
      IssueSeverity.ERROR, "Step requires lists the same step more than once"),
  STEP_PREREQUISITE_CYCLE(IssueSeverity.ERROR, "Step prerequisites form a dependency cycle"),
  UNKNOWN_QUEST_PREREQUISITE(
      IssueSeverity.ERROR, "Quest prerequisite references a quest that does not exist"),
  SELF_QUEST_PREREQUISITE(IssueSeverity.ERROR, "Quest lists itself as a prerequisite"),
  DUPLICATE_QUEST_PREREQUISITE(
      IssueSeverity.ERROR, "Quest prerequisites list the same quest more than once"),
  QUEST_PREREQUISITE_CYCLE(IssueSeverity.ERROR, "Quest prerequisites form a dependency cycle"),
  UNKNOWN_REWARD_TYPE(IssueSeverity.ERROR, "Reward entry type is not a known reward type"),
  UNKNOWN_REGISTRY_REFERENCE(
      IssueSeverity.ERROR,
      "Referenced game object is not registered - step can never complete or reward never grants"),
  INVALID_REWARD_AMOUNT(IssueSeverity.ERROR, "Reward amount or count must be a positive integer"),
  LOCALIZED_TEXT_CONFLICT(
      IssueSeverity.ERROR, "Literal text and localization key are mutually exclusive"),
  LOCALIZED_ARGS_WITHOUT_KEY(
      IssueSeverity.ERROR, "Text arguments require the localization key form"),
  UNKNOWN_CONTEXT_PROVIDER(
      IssueSeverity.ERROR, "Text argument provider type is not a registered ContextValueProvider"),
  INVALID_CONTEXT_ARGUMENT(IssueSeverity.ERROR, "Text argument is not valid for its provider"),
  UNSUPPORTED_STEP_TYPE(
      IssueSeverity.WARNING, "Quest step type is reserved but not supported in this version"),
  UNKNOWN_STORY_TYPE(IssueSeverity.ERROR, "Unknown story entry type"),
  UNKNOWN_THEME_LAYOUT(IssueSeverity.ERROR, "Unknown theme layout"),
  MISSING_THEME_SLOT(IssueSeverity.ERROR, "Theme is missing a required layout slot"),
  UNKNOWN_THEME_SLOT(IssueSeverity.ERROR, "Theme declares a slot the layout does not define"),
  THEME_AREA_OUT_OF_BOUNDS(IssueSeverity.ERROR, "Theme area exceeds the logical viewport bounds"),
  INVALID_THEME_SPRITE(IssueSeverity.ERROR, "Theme sprite is invalid"),
  INVALID_THEME_OPTION(IssueSeverity.ERROR, "Theme option key or value is invalid"),
  INVALID_THEME_COLOR(IssueSeverity.ERROR, "Theme color name or value is invalid"),
  INVALID_THEME_SCALE_LIMITS(IssueSeverity.ERROR, "Theme scale limits are invalid"),
  THEME_LAYOUT_MISMATCH(
      IssueSeverity.ERROR, "Referenced theme uses a layout incompatible with its usage"),
  UNSUPPORTED_SCHEMA(IssueSeverity.ERROR, "Schema version is not supported"),
  CONDITION_FACT_TYPE_MISMATCH(
      IssueSeverity.WARNING, "Condition value type does not match expected fact value type");

  private final IssueSeverity defaultSeverity;
  private final String description;

  IssueCode(IssueSeverity defaultSeverity, String description) {
    this.defaultSeverity = defaultSeverity;
    this.description = description;
  }

  public IssueSeverity defaultSeverity() {
    return this.defaultSeverity;
  }

  public String description() {
    return this.description;
  }
}
