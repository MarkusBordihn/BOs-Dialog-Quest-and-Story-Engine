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

package de.markusbordihn.dialogqueststoryengine.marker;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateChanges;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

final class PlacedMarkerView {

  private MarkerIndex index;
  private MarkerArea area;
  private List<MarkerDefinition> nearbyMarkers = List.of();
  private Set<StateDependency> dependencies = Set.of();
  private Set<WorldStateCondition> worldStateConditions = Set.of();
  private Set<WorldStateCondition> fulfilledWorldStates = Set.of();
  private Map<ResourceLocation, ClientMarker> visibleMarkers = Map.of();
  private PlayerState playerState;
  private PlayerStateChanges changes;

  SnapshotDelta<ResourceLocation, ClientMarker> applyChanges(
      ServerPlayer player,
      PlayerState currentPlayerState,
      MarkerIndex currentIndex,
      MarkerArea currentArea) {
    boolean stateReplaced = this.playerState != currentPlayerState;
    if (stateReplaced) {
      this.close();
      this.playerState = currentPlayerState;
      this.changes = currentPlayerState.startRecordingChanges();
    }

    boolean surroundingsChanged =
        this.index != currentIndex || !currentArea.equals(this.area);
    if (surroundingsChanged) {
      this.index = currentIndex;
      this.area = currentArea;
      this.findNearbyMarkers();
    }

    ConditionContext conditionContext =
        new ConditionContext(player, currentPlayerState, player == null ? null : player.server);
    Set<WorldStateCondition> currentWorldStates =
        this.worldStateConditions.stream()
            .filter(condition -> condition.evaluate(conditionContext))
            .collect(Collectors.toUnmodifiableSet());
    boolean worldChanged = !currentWorldStates.equals(this.fulfilledWorldStates);
    this.fulfilledWorldStates = currentWorldStates;
    boolean dependencyChanged = !Collections.disjoint(this.changes.drain(), this.dependencies);
    if (!stateReplaced && !surroundingsChanged && !worldChanged && !dependencyChanged) {
      return SnapshotDelta.empty();
    }

    Map<ResourceLocation, ClientMarker> previousMarkers = this.visibleMarkers;
    this.visibleMarkers = new LinkedHashMap<>();
    for (MarkerDefinition definition : this.nearbyMarkers) {
      if (definition.visibilityConditions().evaluate(conditionContext)) {
        this.visibleMarkers.put(definition.id(), definition.toClientMarker());
      }
    }
    return SnapshotDelta.between(previousMarkers, this.visibleMarkers);
  }

  void close() {
    if (this.playerState != null) {
      this.playerState.stopRecordingChanges(this.changes);
    }
    this.playerState = null;
  }

  private void findNearbyMarkers() {
    this.nearbyMarkers = this.index.markersIn(this.area);
    this.dependencies = new HashSet<>();
    this.worldStateConditions = new HashSet<>();
    for (MarkerDefinition definition : this.nearbyMarkers) {
      this.dependencies.addAll(definition.visibilityConditions().dependencies());
      definition
          .visibilityConditions()
          .leafConditions()
          .filter(WorldStateCondition.class::isInstance)
          .map(WorldStateCondition.class::cast)
          .forEach(this.worldStateConditions::add);
    }
  }
}
