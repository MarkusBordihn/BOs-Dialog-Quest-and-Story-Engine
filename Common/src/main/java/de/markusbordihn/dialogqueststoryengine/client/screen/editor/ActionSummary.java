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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.ActionType;
import java.util.Locale;

final class ActionSummary {

  private ActionSummary() {}

  static String describe(ActionDataEntry action) {
    String typeName = typeName(action.type());
    ActionEditorSpecs.Spec spec = ActionEditorSpecs.get(action.type());
    String detail = spec != null ? spec.summary().apply(action) : null;
    String base = detail == null || detail.isBlank() ? typeName : typeName + ": " + detail;
    return base + gating(action);
  }

  static String typeName(ActionType type) {
    StringBuilder builder = new StringBuilder();
    for (String word : type.name().split("_")) {
      if (!builder.isEmpty()) {
        builder.append(' ');
      }
      builder.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
    }
    return builder.toString();
  }

  private static String gating(ActionDataEntry action) {
    StringBuilder extra = new StringBuilder();
    if (action.priority() != 0) {
      extra.append("  [P").append(action.priority()).append("]");
    }
    if (!action.condition().isBlank()) {
      extra.append("  [").append(condition(action.condition())).append("]");
    }
    return extra.toString();
  }

  private static String condition(String conditionJson) {
    ConditionEditorSpecs.Kind kind = ConditionEditorSpecs.kindOf(conditionJson);
    JsonObject json = ConditionEditorSpecs.parse(conditionJson);
    ConditionEditorSpecs.Spec spec = ConditionEditorSpecs.get(kind);
    if (kind == ConditionEditorSpecs.Kind.NONE || spec == null || json == null) {
      return "if custom";
    }
    return "if " + spec.summary().apply(json);
  }
}
