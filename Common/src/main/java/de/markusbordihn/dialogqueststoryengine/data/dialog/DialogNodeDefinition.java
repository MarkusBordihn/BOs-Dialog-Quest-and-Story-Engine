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

package de.markusbordihn.dialogqueststoryengine.data.dialog;

import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionalCandidate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public record DialogNodeDefinition(
    String id,
    String speakerKey,
    String textKey,
    List<DialogChoiceDefinition> choices,
    DialogPresentation presentation,
    ConditionGroup conditions,
    Optional<String> fallbackNext,
    List<DialogNodeVariant> variants) {

  public DialogNodeDefinition {
    choices = List.copyOf(choices);
    variants = ConditionalCandidate.inEvaluationOrder(variants);
  }

  public DialogNodeDefinition(
      String id, String speakerKey, String textKey, List<DialogChoiceDefinition> choices) {
    this(
        id,
        speakerKey,
        textKey,
        choices,
        DialogPresentation.EMPTY,
        ConditionGroup.ALWAYS_TRUE,
        Optional.empty(),
        List.of());
  }

  public Set<String> targetNodeIds() {
    Set<String> targetNodeIds = new LinkedHashSet<>();
    for (DialogChoiceDefinition choice : this.choices) {
      choice.next().ifPresent(targetNodeIds::add);
      choice.fallbackNext().ifPresent(targetNodeIds::add);
    }
    this.fallbackNext.ifPresent(targetNodeIds::add);
    return targetNodeIds;
  }
}
