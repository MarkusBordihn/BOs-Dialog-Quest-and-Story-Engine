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

package de.markusbordihn.dialogqueststoryengine.quest.step;

import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepEvent;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepTrigger;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.IndexedQuest;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestContentIndex;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateChanges;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;

final class ActiveQuestSteps {

  private final PlayerState playerState;
  private final QuestContentIndex index;
  private final PlayerStateChanges changes;
  private final Map<QuestStepTrigger, Set<IndexedQuest>> questsByTrigger = new HashMap<>();
  private final Map<ResourceLocation, Set<QuestStepTrigger>> triggersByQuest = new HashMap<>();
  private final Map<ResourceLocation, Integer> startOrder = new HashMap<>();
  private int startedQuests;

  ActiveQuestSteps(PlayerState playerState) {
    this.playerState = playerState;
    this.index = QuestContentIndex.current();
    this.changes = playerState.startRecordingChanges();
    playerState.allQuests().keySet().forEach(this::update);
  }

  static boolean isActive(StepProgress stepProgress) {
    return stepProgress != null && stepProgress.state() == StepState.ACTIVE;
  }

  boolean isOutdated(PlayerState currentPlayerState) {
    return this.playerState != currentPlayerState || this.index != QuestContentIndex.current();
  }

  void close() {
    this.playerState.stopRecordingChanges(this.changes);
  }

  List<IndexedQuest> questsWaitingFor(Collection<QuestStepTrigger> triggers) {
    this.applyChanges();
    return triggers.stream()
        .flatMap(trigger -> this.questsByTrigger.getOrDefault(trigger, Set.of()).stream())
        .distinct()
        .sorted(Comparator.comparing(quest -> this.startOrder.get(quest.id())))
        .toList();
  }

  Set<QuestStepTrigger> triggersOf(QuestStepEvent event) {
    this.applyChanges();
    return this.questsByTrigger.keySet().stream()
        .filter(trigger -> trigger.event() == event)
        .collect(Collectors.toUnmodifiableSet());
  }

  private void applyChanges() {
    Set<ResourceLocation> changedQuests = new HashSet<>();
    for (StateDependency change : this.changes.drain()) {
      if (change instanceof StateDependency.Quest quest) {
        changedQuests.add(quest.questId());
      } else if (change instanceof StateDependency.QuestSteps questSteps) {
        changedQuests.add(questSteps.questId());
      }
    }
    changedQuests.forEach(this::update);
  }

  private void update(ResourceLocation questId) {
    this.removeTriggers(questId);
    QuestProgress questProgress = this.playerState.getQuest(questId);
    if (questProgress == null) {
      this.startOrder.remove(questId);
      return;
    }

    if (!this.startOrder.containsKey(questId)) {
      this.startOrder.put(questId, this.startedQuests++);
    }
    if (questProgress.state() == QuestState.ACTIVE) {
      this.index.quest(questId).ifPresent(quest -> this.addTriggers(quest, questProgress));
    }
  }

  private void addTriggers(IndexedQuest quest, QuestProgress questProgress) {
    Set<QuestStepTrigger> triggers = new HashSet<>();
    for (IndexedQuest.Step step : quest.eventSteps()) {
      if (isActive(questProgress.steps().get(step.definition().id()))) {
        triggers.addAll(step.triggers());
      }
    }
    if (triggers.isEmpty()) {
      return;
    }

    this.triggersByQuest.put(quest.id(), triggers);
    for (QuestStepTrigger trigger : triggers) {
      this.questsByTrigger.computeIfAbsent(trigger, key -> new HashSet<>()).add(quest);
    }
  }

  private void removeTriggers(ResourceLocation questId) {
    Set<QuestStepTrigger> triggers = this.triggersByQuest.remove(questId);
    if (triggers == null) {
      return;
    }

    IndexedQuest quest = this.index.quest(questId).orElseThrow();
    for (QuestStepTrigger trigger : triggers) {
      Set<IndexedQuest> waitingQuests = this.questsByTrigger.get(trigger);
      waitingQuests.remove(quest);
      if (waitingQuests.isEmpty()) {
        this.questsByTrigger.remove(trigger);
      }
    }
  }
}
