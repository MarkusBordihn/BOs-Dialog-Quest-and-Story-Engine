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

package de.markusbordihn.dialogqueststoryengine.interaction.trigger;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AreaTriggerTrackerTest {

  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");
  private static final ResourceLocation NETHER = new ResourceLocation("minecraft", "the_nether");
  private static final UUID PLAYER_UUID = UUID.randomUUID();

  private final List<InteractionDefinition> enteredAreas = new ArrayList<>();

  @BeforeEach
  void setUp() {
    ContentTriggerIndex.rebuild(
        List.of(
            areaDefinition(
                "camp", OVERWORLD, new BlockPos(100, 60, 100), new BlockPos(120, 80, 120))));
  }

  @AfterEach
  void tearDown() {
    ContentTriggerIndex.clear();
    AreaTriggerTracker.clearAll();
  }

  private static InteractionDefinition areaDefinition(
      String path, ResourceLocation dimension, BlockPos minCorner, BlockPos maxCorner) {
    return new InteractionDefinition(
        new ResourceLocation("test", path),
        1,
        InteractionEventType.ON_AREA_ENTER,
        new InteractionBinding.AreaBinding(dimension, minCorner, maxCorner),
        ConditionGroup.ALWAYS_TRUE,
        ActionList.EMPTY,
        false);
  }

  private void move(ResourceLocation dimension, int x, int y, int z) {
    AreaTriggerTracker.handleBlockChange(
        PLAYER_UUID, dimension, new BlockPos(x, y, z), this.enteredAreas::add);
  }

  @Test
  void enteringAreaFiresOnce() {
    move(OVERWORLD, 99, 70, 110);
    assertEquals(0, this.enteredAreas.size());

    move(OVERWORLD, 100, 70, 110);
    assertEquals(1, this.enteredAreas.size());

    move(OVERWORLD, 110, 70, 110);
    assertEquals(1, this.enteredAreas.size());
  }

  @Test
  void reEnteringAreaFiresAgain() {
    move(OVERWORLD, 110, 70, 110);
    move(OVERWORLD, 99, 70, 110);
    move(OVERWORLD, 110, 70, 110);

    assertEquals(2, this.enteredAreas.size());
  }

  @Test
  void otherDimensionDoesNotFire() {
    move(NETHER, 110, 70, 110);

    assertEquals(0, this.enteredAreas.size());
  }

  @Test
  void dimensionChangeExitsAreaAndReEntryFires() {
    move(OVERWORLD, 110, 70, 110);
    move(NETHER, 110, 70, 110);
    move(OVERWORLD, 110, 70, 110);

    assertEquals(2, this.enteredAreas.size());
  }

  @Test
  void startingInsideAreaFiresOnlyAfterLeaving() {
    AreaTriggerTracker.rememberStartPosition(
        PLAYER_UUID, OVERWORLD, new BlockPos(110, 70, 110));
    move(OVERWORLD, 111, 70, 110);
    assertEquals(0, this.enteredAreas.size());

    move(OVERWORLD, 99, 70, 110);
    move(OVERWORLD, 100, 70, 110);
    assertEquals(1, this.enteredAreas.size());
  }

  @Test
  void forgetResetsPlayerTrackingState() {
    move(OVERWORLD, 110, 70, 110);
    AreaTriggerTracker.forget(PLAYER_UUID);
    move(OVERWORLD, 111, 70, 110);

    assertEquals(2, this.enteredAreas.size());
  }
}
