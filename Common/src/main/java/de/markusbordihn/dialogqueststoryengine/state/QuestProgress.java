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

package de.markusbordihn.dialogqueststoryengine.state;

import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.RewardClaimState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public final class QuestProgress {

  private final Map<String, StepProgress> steps;
  private QuestState state;
  private int revision;
  private boolean completionActionsApplied;
  private RewardClaimState rewardClaimState = RewardClaimState.NONE;
  private PlayerState owner;
  private ResourceLocation questId;

  public QuestProgress(QuestState state) {
    this(state, 0, Map.of());
  }

  public QuestProgress(QuestState state, int revision, Map<String, StepProgress> steps) {
    this.state = state;
    this.revision = revision;
    this.steps = new LinkedHashMap<>(steps);
  }

  public QuestState state() {
    return this.state;
  }

  public int revision() {
    return this.revision;
  }

  public boolean completionActionsApplied() {
    return this.completionActionsApplied;
  }

  public Map<String, StepProgress> steps() {
    return Collections.unmodifiableMap(this.steps);
  }

  void attachTo(PlayerState owner, ResourceLocation questId) {
    this.owner = owner;
    this.questId = questId;
  }

  void detach() {
    this.owner = null;
  }

  public void setState(QuestState newState) {
    this.state = newState;
    this.bump();
    if (this.owner != null) {
      this.owner.recordChange(new StateDependency.Quest(this.questId));
    }
  }

  public void putStep(String stepId, StepProgress stepProgress) {
    StepProgress previous = this.steps.put(stepId, stepProgress);
    this.bump();
    if (this.owner != null) {
      boolean sameStepState = previous != null && previous.state() == stepProgress.state();
      this.owner.recordChange(
          sameStepState
              ? new StateDependency.QuestStepProgress(this.questId)
              : new StateDependency.QuestSteps(this.questId));
    }
  }

  public void setCompletionActionsApplied(boolean completionActionsApplied) {
    this.completionActionsApplied = completionActionsApplied;
  }

  public RewardClaimState rewardClaimState() {
    return this.rewardClaimState;
  }

  public void setRewardClaimState(RewardClaimState rewardClaimState) {
    this.rewardClaimState = rewardClaimState;
    this.bump();
  }

  public void restoreRewardClaimState(RewardClaimState rewardClaimState) {
    this.rewardClaimState = rewardClaimState;
  }

  public StepProgress incrementStep(String stepId, int delta) {
    StepProgress current = this.steps.getOrDefault(stepId, StepProgress.locked());
    StepProgress updated = current.withProgress(current.progress() + delta);
    this.putStep(stepId, updated);
    return updated;
  }

  private void bump() {
    this.revision++;
  }
}
