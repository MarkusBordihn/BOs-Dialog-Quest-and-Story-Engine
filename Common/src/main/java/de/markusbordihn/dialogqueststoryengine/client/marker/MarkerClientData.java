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

package de.markusbordihn.dialogqueststoryengine.client.marker;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public final class MarkerClientData {

  private static final Map<ResourceLocation, ClientMarker> markersById = new LinkedHashMap<>();
  private static volatile List<ClientMarker> markers = List.of();

  private MarkerClientData() {}

  public static List<ClientMarker> getMarkers() {
    return markers;
  }

  public static synchronized void apply(
      boolean reset, List<ClientMarker> changedMarkers, List<ResourceLocation> removedMarkerIds) {
    if (reset) {
      markersById.clear();
    }
    removedMarkerIds.forEach(markersById::remove);
    for (ClientMarker marker : changedMarkers) {
      markersById.put(marker.id(), marker);
    }
    markers = List.copyOf(markersById.values());
  }

  public static synchronized void clear() {
    markersById.clear();
    markers = List.of();
  }
}
