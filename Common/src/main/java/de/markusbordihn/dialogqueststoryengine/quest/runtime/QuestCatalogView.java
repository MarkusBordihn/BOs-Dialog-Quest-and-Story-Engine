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

import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class QuestCatalogView {

  private final AffectedQuestTracker tracker = new AffectedQuestTracker();
  private Map<ResourceLocation, QuestDisplayCatalogEntry> entries = Map.of();

  public SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> applyStateChanges(
      ServerPlayer player, PlayerState playerState) {
    return this.tracker.isOutdated(playerState)
        ? this.rebuild(player, playerState)
        : this.update(player, playerState, this.tracker.drainStateChanges(player));
  }

  public SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> applyStateAndWorldChanges(
      ServerPlayer player, PlayerState playerState) {
    return this.tracker.isOutdated(playerState)
        ? this.rebuild(player, playerState)
        : this.update(player, playerState, this.tracker.drainStateAndWorldChanges(player));
  }

  public void close() {
    this.tracker.stop();
  }

  private SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> rebuild(
      ServerPlayer player, PlayerState playerState) {
    this.tracker.restart(player, playerState);
    Map<ResourceLocation, QuestDisplayCatalogEntry> previousEntries = this.entries;
    this.entries = new HashMap<>();
    for (QuestDisplayCatalogEntry entry :
        QuestDisplayCatalogService.visibleCatalog(player, playerState)) {
      this.entries.put(entry.questId(), entry);
    }
    return SnapshotDelta.between(previousEntries, this.entries);
  }

  private SnapshotDelta<ResourceLocation, QuestDisplayCatalogEntry> update(
      ServerPlayer player, PlayerState playerState, Set<IndexedQuest> affectedQuests) {
    if (affectedQuests.isEmpty()) {
      return SnapshotDelta.empty();
    }

    List<QuestDisplayCatalogEntry> changed = new ArrayList<>();
    List<ResourceLocation> removed = new ArrayList<>();
    for (IndexedQuest quest : this.withVisibilityDependents(player, playerState, affectedQuests)) {
      if (!QuestDisplayCatalogService.isVisible(player, playerState, quest.definition())) {
        if (this.entries.remove(quest.id()) != null) {
          removed.add(quest.id());
        }
        continue;
      }

      QuestDisplayCatalogEntry entry =
          QuestDisplayCatalogService.buildEntry(player, playerState, quest.definition());
      if (!entry.equals(this.entries.put(quest.id(), entry))) {
        changed.add(entry);
      }
    }
    return new SnapshotDelta<>(changed, removed);
  }

  private Set<IndexedQuest> withVisibilityDependents(
      ServerPlayer player, PlayerState playerState, Set<IndexedQuest> affectedQuests) {
    Set<IndexedQuest> quests = new LinkedHashSet<>(affectedQuests);
    for (IndexedQuest quest : affectedQuests) {
      boolean visible =
          QuestDisplayCatalogService.isVisible(player, playerState, quest.definition());
      if (visible != this.entries.containsKey(quest.id())) {
        quests.addAll(this.tracker.index().dependentsOf(quest));
      }
    }
    return quests;
  }
}
