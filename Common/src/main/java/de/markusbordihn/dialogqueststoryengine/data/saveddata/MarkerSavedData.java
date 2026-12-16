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

package de.markusbordihn.dialogqueststoryengine.data.saveddata;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class MarkerSavedData extends SavedData {

  private static final String DATA_NAME = Constants.MOD_ID + "_marker_data";
  private static final String TAG_MARKERS = "Markers";

  private final Map<ResourceLocation, MarkerDefinition> markers = new LinkedHashMap<>();
  private long syncVersion;

  public MarkerSavedData() {}

  public MarkerSavedData(CompoundTag tag) {
    ListTag markerList = tag.getList(TAG_MARKERS, Tag.TAG_COMPOUND);
    for (int i = 0; i < markerList.size(); i++) {
      MarkerDefinition definition = MarkerDefinition.load(markerList.getCompound(i));
      if (definition != null) {
        this.markers.put(definition.id(), definition);
      }
    }
  }

  public static MarkerSavedData get(MinecraftServer server) {
    return server
        .overworld()
        .getDataStorage()
        .computeIfAbsent(MarkerSavedData::new, MarkerSavedData::new, DATA_NAME);
  }

  public void register(MarkerDefinition definition) {
    this.markers.put(definition.id(), definition);
    this.syncVersion++;
    this.setDirty();
  }

  public boolean remove(ResourceLocation id) {
    boolean removed = this.markers.remove(id) != null;
    if (removed) {
      this.syncVersion++;
      this.setDirty();
    }
    return removed;
  }

  public int removeByTarget(MarkerTarget target) {
    int sizeBefore = this.markers.size();
    this.markers.values().removeIf(definition -> definition.target().equals(target));
    int removed = sizeBefore - this.markers.size();
    if (removed > 0) {
      this.syncVersion++;
      this.setDirty();
    }
    return removed;
  }

  public List<MarkerDefinition> all() {
    return new ArrayList<>(this.markers.values());
  }

  public int size() {
    return this.markers.size();
  }

  public long getSyncVersion() {
    return this.syncVersion;
  }

  @Override
  public CompoundTag save(CompoundTag tag) {
    ListTag markerList = new ListTag();
    for (MarkerDefinition definition : this.markers.values()) {
      markerList.add(definition.save());
    }
    tag.put(TAG_MARKERS, markerList);
    return tag;
  }
}
