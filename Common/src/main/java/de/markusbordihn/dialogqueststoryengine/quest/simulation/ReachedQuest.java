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

package de.markusbordihn.dialogqueststoryengine.quest.simulation;

import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.ManualStepType;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ReachedQuest {

  private final QuestDefinition definition;
  private final Set<String> activeSteps = new HashSet<>();
  private final Set<String> completedSteps = new HashSet<>();
  private boolean completed;
  private boolean failed;

  ReachedQuest(QuestDefinition definition) {
    this.definition = definition;
    this.completeWorldDrivenSteps();
  }

  QuestDefinition definition() {
    return this.definition;
  }

  boolean isCompleted() {
    return this.completed;
  }

  boolean isActiveStep(String stepId) {
    return this.activeSteps.contains(stepId);
  }

  void completeStep(String stepId) {
    this.completedSteps.add(stepId);
    this.completeWorldDrivenSteps();
  }

  void complete() {
    this.completed = true;
  }

  void fail() {
    this.failed = true;
  }

  boolean hasReached(QuestState state) {
    return switch (state) {
      case NOT_STARTED, ACTIVE -> true;
      case COMPLETED -> this.completed;
      case FAILED -> this.failed;
    };
  }

  boolean hasReached(String stepId, StepState state) {
    RawQuestStep step = this.definition.logic().steps().get(stepId);
    if (step == null) {
      return false;
    }

    return switch (state) {
      case LOCKED -> !step.requires().isEmpty();
      case ACTIVE -> this.activeSteps.contains(stepId);
      case COMPLETED -> this.completedSteps.contains(stepId);
      case SKIPPED -> this.completed && this.completesWithAnyStep();
      case FAILED, HIDDEN -> false;
    };
  }

  List<String> incompleteSteps() {
    return this.definition.logic().steps().keySet().stream()
        .filter(stepId -> !this.completedSteps.contains(stepId))
        .toList();
  }

  private void completeWorldDrivenSteps() {
    Map<String, RawQuestStep> steps = this.definition.logic().steps();
    boolean changed = true;
    while (changed) {
      changed = false;
      for (RawQuestStep step : steps.values()) {
        if (!this.completedSteps.containsAll(step.requires())
            || !this.activeSteps.add(step.id())) {
          continue;
        }

        if (!ManualStepType.TYPE_ID.equals(step.type())) {
          this.completedSteps.add(step.id());
          changed = true;
        }
      }
    }

    this.completed |=
        this.completesWithAnyStep()
            ? !this.completedSteps.isEmpty()
            : !steps.isEmpty() && this.completedSteps.containsAll(steps.keySet());
  }

  private boolean completesWithAnyStep() {
    return this.definition.logic().completionPolicy() == CompletionPolicy.ANY_STEP;
  }
}
