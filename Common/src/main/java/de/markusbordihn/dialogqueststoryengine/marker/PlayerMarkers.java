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

import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestMarkerView;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

final class PlayerMarkers {

  private final PlacedMarkerView placedMarkers = new PlacedMarkerView();
  private final QuestMarkerView questMarkers = new QuestMarkerView();
  private MarkerArea area;

  SnapshotDelta<ResourceLocation, ClientMarker> applyChanges(
      ServerPlayer player, PlayerState playerState) {
    MarkerArea currentArea = MarkerArea.around(player);
    boolean playerMoved = !currentArea.equals(this.area);
    this.area = currentArea;

    SnapshotDelta<ResourceLocation, ClientMarker> placedDelta =
        this.placedMarkers.applyChanges(
            player, playerState, MarkerService.currentIndex(player.server), currentArea);
    if (!MarkersConfig.isAutoQuestMarkers()) {
      return placedDelta;
    }

    SnapshotDelta<ResourceLocation, ClientMarker> questDelta =
        this.questMarkers.applyChanges(player, playerState, playerMoved);
    return new SnapshotDelta<>(
        concat(placedDelta.changed(), questDelta.changed()),
        concat(placedDelta.removed(), questDelta.removed()));
  }

  void close() {
    this.placedMarkers.close();
    this.questMarkers.close();
  }

  private static <T> List<T> concat(List<T> first, List<T> second) {
    if (first.isEmpty()) {
      return second;
    }

    List<T> joined = new ArrayList<>(first);
    joined.addAll(second);
    return joined;
  }
}
