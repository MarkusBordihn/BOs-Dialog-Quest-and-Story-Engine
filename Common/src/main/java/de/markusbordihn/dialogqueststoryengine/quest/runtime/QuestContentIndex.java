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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepEvent;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public final class QuestContentIndex {

  private static volatile QuestContentIndex current;

  private final long contentVersion;
  private final Map<ResourceLocation, IndexedQuest> quests = new LinkedHashMap<>();
  private final Map<StateDependency, Set<IndexedQuest>> questsByDependency = new HashMap<>();
  private final Map<WorldStateCondition, Set<IndexedQuest>> questsByWorldState =
      new LinkedHashMap<>();
  private final List<IndexedQuest> markerQuests;
  private final boolean reactingToBlockChange;

  private QuestContentIndex(
      long contentVersion,
      Collection<QuestDefinition> definitions,
      Map<ResourceLocation, IndexedQuest> previousQuests) {
    this.contentVersion = contentVersion;
    for (QuestDefinition definition : definitions) {
      IndexedQuest quest =
          new IndexedQuest(definition, Optional.ofNullable(previousQuests.get(definition.id())));
      this.quests.put(quest.id(), quest);
      this.addDependencies(quest);
    }
    this.markerQuests =
        this.quests.values().stream().filter(quest -> !quest.markerTargets().isEmpty()).toList();
    this.reactingToBlockChange =
        this.quests.values().stream()
            .flatMap(quest -> quest.eventSteps().stream())
            .flatMap(step -> step.triggers().stream())
            .anyMatch(trigger -> trigger.event() == QuestStepEvent.BLOCK_CHANGE);
  }

  public static QuestContentIndex current() {
    QuestContentIndex index = current;
    long contentVersion = QuestContentRegistry.version();
    if (index == null || index.contentVersion != contentVersion) {
      index =
          new QuestContentIndex(
              contentVersion, QuestContentRegistry.all(), index == null ? Map.of() : index.quests);
      current = index;
    }
    return index;
  }

  public Optional<IndexedQuest> quest(ResourceLocation questId) {
    return Optional.ofNullable(this.quests.get(questId));
  }

  public boolean hasBlockChangeSteps() {
    return this.reactingToBlockChange;
  }

  List<IndexedQuest> markerQuests() {
    return this.markerQuests;
  }

  Set<IndexedQuest> questsDependingOn(StateDependency dependency) {
    return this.questsByDependency.getOrDefault(dependency, Set.of());
  }

  Set<IndexedQuest> questsDependingOn(WorldStateCondition condition) {
    return this.questsByWorldState.getOrDefault(condition, Set.of());
  }

  Set<WorldStateCondition> worldStateConditions() {
    return this.questsByWorldState.keySet();
  }

  List<IndexedQuest> dependentsOf(IndexedQuest quest) {
    return QuestContentRegistry.dependentsOf(quest.id()).stream()
        .map(this.quests::get)
        .filter(dependent -> dependent != null)
        .toList();
  }

  private void addDependencies(IndexedQuest quest) {
    this.addDependency(new StateDependency.Quest(quest.id()), quest);
    if (!quest.markerTargets().isEmpty()) {
      this.addDependency(new StateDependency.QuestSteps(quest.id()), quest);
    }
    for (ResourceLocation prerequisite : quest.definition().logic().prerequisites().quests()) {
      this.addDependency(new StateDependency.Quest(prerequisite), quest);
    }

    Optional<Condition> visibility = quest.definition().logic().visibilityCondition();
    if (visibility.isEmpty()) {
      return;
    }

    visibility.get().dependencies().forEach(dependency -> this.addDependency(dependency, quest));
    ConditionGroup.leafConditionsOf(visibility.get())
        .filter(WorldStateCondition.class::isInstance)
        .map(WorldStateCondition.class::cast)
        .forEach(
            condition ->
                this.questsByWorldState
                    .computeIfAbsent(condition, key -> new LinkedHashSet<>())
                    .add(quest));
  }

  private void addDependency(StateDependency dependency, IndexedQuest quest) {
    this.questsByDependency
        .computeIfAbsent(dependency, key -> new LinkedHashSet<>())
        .add(quest);
  }
}
