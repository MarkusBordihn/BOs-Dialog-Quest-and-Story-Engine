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

package de.markusbordihn.dialogqueststoryengine.session;

import de.markusbordihn.dialogqueststoryengine.config.DialogConfig;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDisplayEntry;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.UnavailableChoiceMode;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import java.util.ArrayList;
import java.util.List;

final class DialogChoiceProjection {

  private DialogChoiceProjection() {}

  static List<DialogChoiceDisplayEntry> project(
      DialogDefinition dialog, DialogNodeDefinition node, ConditionContext conditionContext) {
    List<DialogChoiceDisplayEntry> entries = new ArrayList<>();
    for (DialogChoiceDefinition choice : node.choices()) {
      if (DialogMemory.isConsumed(
          conditionContext.playerState(), dialog.id(), node.id(), choice)) {
        continue;
      }

      if (choice.conditions().evaluate(conditionContext)) {
        entries.add(DialogChoiceDisplayEntry.available(choice.id(), choice.labelKey()));
      } else if (unavailableMode(dialog, choice) == UnavailableChoiceMode.LOCK) {
        entries.add(
            DialogChoiceDisplayEntry.locked(
                choice.id(), choice.labelKey(), choice.unavailableReasonKey()));
      }
    }
    return entries;
  }

  private static UnavailableChoiceMode unavailableMode(
      DialogDefinition dialog, DialogChoiceDefinition choice) {
    return choice
        .unavailable()
        .or(dialog::unavailableChoices)
        .orElseGet(DialogConfig::getUnavailableChoices);
  }
}
