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

package de.markusbordihn.dialogqueststoryengine.data.quest;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;

public record QuestStepTrigger(QuestStepEvent event, Optional<Object> subject) {

  public static final Set<QuestStepTrigger> EVERY_EVENT =
      Arrays.stream(QuestStepEvent.values())
          .map(QuestStepTrigger::any)
          .collect(Collectors.toUnmodifiableSet());

  private static final int MAXIMUM_CHUNK_DISTANCE = 4;

  public static QuestStepTrigger any(QuestStepEvent event) {
    return new QuestStepTrigger(event, Optional.empty());
  }

  public static QuestStepTrigger entityInteract(UUID entityId) {
    return new QuestStepTrigger(QuestStepEvent.ENTITY_INTERACT, Optional.of(entityId));
  }

  public static QuestStepTrigger entityInteract(ResourceLocation entityTypeId) {
    return new QuestStepTrigger(QuestStepEvent.ENTITY_INTERACT, Optional.of(entityTypeId));
  }

  public static QuestStepTrigger entityKilled(ResourceLocation entityTypeId) {
    return new QuestStepTrigger(QuestStepEvent.ENTITY_KILLED, Optional.of(entityTypeId));
  }

  public static QuestStepTrigger itemPickup(Item item) {
    return new QuestStepTrigger(QuestStepEvent.ITEM_PICKUP, Optional.of(item));
  }

  public static QuestStepTrigger blockChange(ResourceLocation dimension) {
    return new QuestStepTrigger(QuestStepEvent.BLOCK_CHANGE, Optional.of(dimension));
  }

  public static QuestStepTrigger blockChange(ResourceLocation dimension, ChunkPos chunkPos) {
    return new QuestStepTrigger(
        QuestStepEvent.BLOCK_CHANGE, Optional.of(new ChunkSubject(dimension, chunkPos)));
  }

  public static Set<QuestStepTrigger> blockChangeWithin(
      ResourceLocation dimension, BlockPos center, int radius) {
    if (SectionPos.blockToSectionCoord(radius) >= MAXIMUM_CHUNK_DISTANCE) {
      return Set.of(blockChange(dimension));
    }

    Set<QuestStepTrigger> triggers = new HashSet<>();
    ChunkPos minimum = new ChunkPos(center.offset(-radius, 0, -radius));
    ChunkPos maximum = new ChunkPos(center.offset(radius, 0, radius));
    for (int chunkX = minimum.x; chunkX <= maximum.x; chunkX++) {
      for (int chunkZ = minimum.z; chunkZ <= maximum.z; chunkZ++) {
        triggers.add(blockChange(dimension, new ChunkPos(chunkX, chunkZ)));
      }
    }
    return triggers;
  }

  private record ChunkSubject(ResourceLocation dimension, ChunkPos chunkPos) {}
}
