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

package de.markusbordihn.dialogqueststoryengine.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class ChunkIndexTest {

  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");
  private static final ResourceLocation NETHER = new ResourceLocation("minecraft", "the_nether");

  private static List<Integer> at(ChunkIndex<Integer> index, BlockPos blockPos) {
    List<Integer> values = new ArrayList<>();
    index.forEachCandidateAt(OVERWORLD, blockPos, values::add);
    return values;
  }

  @Test
  void nearbyBlocksMatchAFullScan() {
    Random random = new Random(42);
    ChunkIndex<BlockPos> index = new ChunkIndex<>();
    Map<BlockPos, ChunkPos> blocks = new HashMap<>();
    for (int i = 0; i < 2000; i++) {
      BlockPos blockPos = new BlockPos(random.nextInt(800) - 400, 64, random.nextInt(800) - 400);
      if (blocks.put(blockPos, new ChunkPos(blockPos)) == null) {
        index.addBlock(OVERWORLD, blockPos, blockPos);
      }
    }

    for (int i = 0; i < 50; i++) {
      ChunkPos center = new ChunkPos(random.nextInt(50) - 25, random.nextInt(50) - 25);
      Set<BlockPos> expected = new HashSet<>();
      blocks.forEach(
          (blockPos, chunkPos) -> {
            if (chunkPos.getChessboardDistance(center) <= 2) {
              expected.add(blockPos);
            }
          });
      Set<BlockPos> actual = new HashSet<>();
      index.forEachCandidateNear(OVERWORLD, center, 2, actual::add);
      assertEquals(expected, actual);
    }
  }

  @Test
  void boxIsFoundInEveryChunkItTouches() {
    ChunkIndex<Integer> index = new ChunkIndex<>();
    index.addBox(OVERWORLD, new BlockPos(-1, 0, -1), new BlockPos(16, 10, 0), 7);

    assertEquals(List.of(7), at(index, new BlockPos(-16, 5, -16)));
    assertEquals(List.of(7), at(index, new BlockPos(31, 5, 15)));
    assertEquals(List.of(), at(index, new BlockPos(32, 5, 0)));
  }

  @Test
  void worldSizedBoxIsReportedOnceAndOnlyInItsDimension() {
    ChunkIndex<Integer> index = new ChunkIndex<>();
    index.addBox(
        OVERWORLD, new BlockPos(-29999984, 0, -29999984), new BlockPos(29999984, 10, 29999984), 1);

    assertEquals(List.of(1), at(index, BlockPos.ZERO));
    List<Integer> netherValues = new ArrayList<>();
    index.forEachCandidateAt(NETHER, BlockPos.ZERO, netherValues::add);
    assertEquals(List.of(), netherValues);
  }
}
