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

import com.google.common.collect.Iterables;
import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.content.marker.MarkerContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestMarkerDeriver;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

public final class MarkerService {

  private static MarkerIndex markerIndex;
  private static MarkerSavedData indexedSavedData;
  private static long indexedSavedDataVersion;
  private static long indexedContentVersion;

  private MarkerService() {}

  public static List<ClientMarker> visibleMarkersFor(
      ServerPlayer player, PlayerState playerState) {
    if (!MarkersConfig.isMarkersEnabled()) {
      return List.of();
    }

    List<ClientMarker> markers = new ArrayList<>();
    ConditionContext conditionContext = new ConditionContext(player, playerState, player.server);
    List<MarkerDefinition> nearbyMarkers =
        indexFor(MarkerSavedData.get(player.server))
            .markersNear(
                player.level().dimension().location(),
                player.chunkPosition(),
                MarkersConfig.getMarkerSyncChunkRadius());
    for (MarkerDefinition definition : nearbyMarkers) {
      if (definition.visibilityConditions().evaluate(conditionContext)) {
        markers.add(definition.toClientMarker());
      }
    }

    if (MarkersConfig.isAutoQuestMarkers()) {
      markers.addAll(QuestMarkerDeriver.derive(player, playerState));
    }

    return markers;
  }

  static Set<WorldStateCondition> fulfilledWorldStateConditions(
      ServerPlayer player, PlayerState playerState) {
    return indexFor(MarkerSavedData.get(player.server))
        .fulfilledWorldStateConditions(
            new ConditionContext(player, playerState, player.server));
  }

  public static void clearIndex() {
    markerIndex = null;
    indexedSavedData = null;
  }

  private static MarkerIndex indexFor(MarkerSavedData savedData) {
    if (markerIndex == null
        || indexedSavedData != savedData
        || indexedSavedDataVersion != savedData.getSyncVersion()
        || indexedContentVersion != MarkerContentRegistry.version()) {
      indexedSavedData = savedData;
      indexedSavedDataVersion = savedData.getSyncVersion();
      indexedContentVersion = MarkerContentRegistry.version();
      markerIndex = new MarkerIndex(Iterables.concat(MarkerContentRegistry.all(), savedData.all()));
    }
    return markerIndex;
  }
}
