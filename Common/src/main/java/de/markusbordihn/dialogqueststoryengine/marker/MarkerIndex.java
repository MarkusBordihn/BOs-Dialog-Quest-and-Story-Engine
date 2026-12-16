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

import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.utils.ChunkIndex;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;

final class MarkerIndex {

  private final ChunkIndex<MarkerDefinition> blockMarkers = new ChunkIndex<>();
  private final List<MarkerDefinition> entityMarkers = new ArrayList<>();

  MarkerIndex(Iterable<MarkerDefinition> definitions) {
    for (MarkerDefinition definition : definitions) {
      if (definition.target() instanceof MarkerTarget.BlockTarget blockTarget) {
        this.blockMarkers.addBlock(blockTarget.dimension(), blockTarget.blockPos(), definition);
      } else {
        this.entityMarkers.add(definition);
      }
    }
  }

  List<MarkerDefinition> markersNear(
      ResourceLocation dimension, ChunkPos chunkPos, int chunkRadius) {
    List<MarkerDefinition> markers = new ArrayList<>(this.entityMarkers);
    this.blockMarkers.forEachCandidateNear(dimension, chunkPos, chunkRadius, markers::add);
    return markers;
  }
}
