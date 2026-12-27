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

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class QuestMarkerView {

  private final AffectedQuestTracker tracker = new AffectedQuestTracker();
  private Map<ResourceLocation, List<ClientMarker>> markersByQuest = Map.of();

  private List<ClientMarker> markers() {
    return this.markersByQuest.values().stream().flatMap(List::stream).toList();
  }

  public SnapshotDelta<ResourceLocation, ClientMarker> applyChanges(
      ServerPlayer player, PlayerState playerState, boolean playerMoved) {
    if (this.tracker.isOutdated(playerState)) {
      return this.rebuild(player, playerState);
    }

    Set<IndexedQuest> affectedQuests = this.tracker.drainStateAndWorldChanges(player);
    if (playerMoved) {
      affectedQuests.addAll(
          this.tracker.index().questsDependingOn(StateDependency.ANY_CHANGE));
    }
    return this.update(player, playerState, affectedQuests);
  }

  public void close() {
    this.tracker.stop();
  }

  private SnapshotDelta<ResourceLocation, ClientMarker> rebuild(
      ServerPlayer player, PlayerState playerState) {
    this.tracker.restart(player, playerState);
    List<ClientMarker> previousMarkers = this.markers();
    this.markersByQuest = new HashMap<>();
    for (IndexedQuest quest : this.tracker.index().markerQuests()) {
      List<ClientMarker> markers = QuestMarkerDeriver.derive(player, playerState, quest);
      if (!markers.isEmpty()) {
        this.markersByQuest.put(quest.id(), markers);
      }
    }
    return SnapshotDelta.between(byId(previousMarkers), byId(this.markers()));
  }

  private SnapshotDelta<ResourceLocation, ClientMarker> update(
      ServerPlayer player, PlayerState playerState, Set<IndexedQuest> affectedQuests) {
    List<ClientMarker> changed = new ArrayList<>();
    List<ResourceLocation> removed = new ArrayList<>();
    for (IndexedQuest quest : affectedQuests) {
      List<ClientMarker> markers = QuestMarkerDeriver.derive(player, playerState, quest);
      List<ClientMarker> previousMarkers =
          markers.isEmpty()
              ? this.markersByQuest.remove(quest.id())
              : this.markersByQuest.put(quest.id(), markers);
      if (previousMarkers == null) {
        changed.addAll(markers);
      } else if (!previousMarkers.equals(markers)) {
        SnapshotDelta<ResourceLocation, ClientMarker> delta =
            SnapshotDelta.between(byId(previousMarkers), byId(markers));
        changed.addAll(delta.changed());
        removed.addAll(delta.removed());
      }
    }
    return new SnapshotDelta<>(changed, removed);
  }

  private static Map<ResourceLocation, ClientMarker> byId(List<ClientMarker> markers) {
    Map<ResourceLocation, ClientMarker> markersById = new LinkedHashMap<>();
    markers.forEach(marker -> markersById.put(marker.id(), marker));
    return markersById;
  }
}
