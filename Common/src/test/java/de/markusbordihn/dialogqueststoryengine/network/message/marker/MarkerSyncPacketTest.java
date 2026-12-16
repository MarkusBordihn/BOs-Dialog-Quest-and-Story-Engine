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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MarkerSyncPacketTest {

  @Test
  void bufferRoundTripPreservesAllMarkerKinds() {
    ClientMarker entityMarker =
        new ClientMarker(
            new ResourceLocation("test", "entity_marker"),
            new ResourceLocation("minecraft", "writable_book"),
            new MarkerTarget.EntityTarget(UUID.fromString("550e8400-e29b-41d4-a716-446655440000")),
            MarkerAppearance.DEFAULT,
            Optional.empty());
    ClientMarker entityTypeMarker =
        new ClientMarker(
            new ResourceLocation("test", "entity_type_marker"),
            new ResourceLocation("minecraft", "dirt"),
            new MarkerTarget.EntityTypeTarget(new ResourceLocation("minecraft", "villager")),
            new MarkerAppearance(0.0f, 0.9f, 0.0f, 0.6f, 0.5f, 0xFF35E0D5, true, true, false),
            Optional.of(
                new MarkerStatusText(
                    true,
                    "wants {current} of {required} sheep",
                    Optional.of(new ResourceLocation("test", "villager_quest")),
                    Optional.of("collect"),
                    0xFFFFFF55)));
    ClientMarker blockMarker =
        new ClientMarker(
            new ResourceLocation("test", "block_marker"),
            new ResourceLocation("minecraft", "chest"),
            new MarkerTarget.BlockTarget(
                new ResourceLocation("minecraft", "overworld"), new BlockPos(10, 64, -5)),
            MarkerAppearance.DEFAULT,
            Optional.empty());

    MarkerSyncPacket packet =
        new MarkerSyncPacket(
            true,
            List.of(entityMarker, entityTypeMarker, blockMarker),
            List.of(new ResourceLocation("test", "removed_marker")));

    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    packet.write(buffer);
    MarkerSyncPacket restored = MarkerSyncPacket.create(buffer);

    assertEquals(packet, restored);
  }

  @Test
  void largeChangesAreSplitIntoPagesWithinTheReadLimit() {
    List<ResourceLocation> removedIds =
        IntStream.range(0, 300)
            .mapToObj(index -> new ResourceLocation("test", "marker_" + index))
            .toList();

    List<MarkerSyncPacket> packets = MarkerSyncPacket.paged(true, List.of(), removedIds);

    List<ResourceLocation> restoredIds = new ArrayList<>();
    for (MarkerSyncPacket packet : packets) {
      FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
      packet.write(buffer);
      restoredIds.addAll(MarkerSyncPacket.create(buffer).removedMarkerIds());
    }
    assertEquals(3, packets.size());
    assertEquals(removedIds, restoredIds);
    assertEquals(
        List.of(true, false, false), packets.stream().map(MarkerSyncPacket::reset).toList());
  }

  @Test
  void onlyAResetIsSentWithoutChanges() {
    assertEquals(0, MarkerSyncPacket.paged(false, List.of(), List.of()).size());
    assertEquals(1, MarkerSyncPacket.paged(true, List.of(), List.of()).size());
  }
}
