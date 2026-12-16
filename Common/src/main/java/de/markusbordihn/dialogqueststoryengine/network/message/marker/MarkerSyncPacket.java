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

package de.markusbordihn.dialogqueststoryengine.network.message.marker;

import com.google.common.collect.Lists;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.client.marker.MarkerClientData;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.network.NetworkMessageRecord;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record MarkerSyncPacket(
    boolean reset, List<ClientMarker> changedMarkers, List<ResourceLocation> removedMarkerIds)
    implements NetworkMessageRecord {

  public static final int MAXIMUM_ENTRIES = 128;

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.tryParse(Constants.MOD_ID + ":marker_sync");

  public static List<MarkerSyncPacket> paged(
      boolean reset, List<ClientMarker> changedMarkers, List<ResourceLocation> removedMarkerIds) {
    List<List<ClientMarker>> changedPages = Lists.partition(changedMarkers, MAXIMUM_ENTRIES);
    List<List<ResourceLocation>> removedPages = Lists.partition(removedMarkerIds, MAXIMUM_ENTRIES);
    int pageCount = Math.max(reset ? 1 : 0, Math.max(changedPages.size(), removedPages.size()));

    List<MarkerSyncPacket> packets = new ArrayList<>(pageCount);
    for (int i = 0; i < pageCount; i++) {
      packets.add(
          new MarkerSyncPacket(
              reset && i == 0,
              i < changedPages.size() ? changedPages.get(i) : List.of(),
              i < removedPages.size() ? removedPages.get(i) : List.of()));
    }
    return packets;
  }

  public static MarkerSyncPacket create(FriendlyByteBuf buffer) {
    return new MarkerSyncPacket(
        buffer.readBoolean(),
        buffer.readCollection(
            FriendlyByteBuf.limitValue(ArrayList::new, MAXIMUM_ENTRIES),
            ClientMarker::readFromBuffer),
        buffer.readCollection(
            FriendlyByteBuf.limitValue(ArrayList::new, MAXIMUM_ENTRIES),
            FriendlyByteBuf::readResourceLocation));
  }

  @Override
  public void write(FriendlyByteBuf buffer) {
    buffer.writeBoolean(this.reset);
    buffer.writeCollection(
        this.changedMarkers, (elementBuffer, marker) -> marker.writeToBuffer(elementBuffer));
    buffer.writeCollection(this.removedMarkerIds, FriendlyByteBuf::writeResourceLocation);
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public void handleClient() {
    MarkerClientData.apply(this.reset, this.changedMarkers, this.removedMarkerIds);
  }
}
