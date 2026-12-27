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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class InteractionSavedDataTest {

  private static final UUID TARGET_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");

  private static InteractionEntry entry(InteractionType type, String label) {
    return InteractionEntry.forBlockInteract(
        TARGET_ID, new BlockPos(1, 64, 1), TargetKind.BLOCK, type, label, OVERWORLD);
  }

  @Test
  void changingTheTypeMovesTheEntry() {
    InteractionSavedData data = new InteractionSavedData();
    InteractionEntry original = entry(InteractionType.RIGHT_CLICK, "Plate");
    data.register(original);

    InteractionEntry edited = original.withEdits(InteractionType.STEP_ON, "Plate");
    Optional<InteractionEntry> saved =
        data.registerUnlessOccupied(Optional.of(original.eventType()), edited);

    assertEquals(
        Optional.of(InteractionEventType.ON_STEP_ON), saved.map(InteractionEntry::eventType));
    assertFalse(data.hasInteraction(TARGET_ID, InteractionEventType.ON_BLOCK_INTERACT));
    assertTrue(data.hasInteraction(TARGET_ID, InteractionEventType.ON_STEP_ON));
    assertEquals(1, data.size());
  }

  @Test
  void newEntriesKeepTheOtherEntriesOfTheTarget() {
    InteractionSavedData data = new InteractionSavedData();
    data.register(entry(InteractionType.RIGHT_CLICK, "Door"));

    data.registerUnlessOccupied(Optional.empty(), entry(InteractionType.STEP_ON, "Plate"));

    assertEquals(2, data.size());
    assertEquals(
        "Door", data.getInteraction(TARGET_ID, InteractionEventType.ON_BLOCK_INTERACT).label());
  }

  @Test
  void usedTypesAreNeverOverwritten() {
    InteractionSavedData data = new InteractionSavedData();
    InteractionEntry door = entry(InteractionType.RIGHT_CLICK, "Door");
    InteractionEntry plate = entry(InteractionType.STEP_ON, "Plate");
    data.register(door);
    data.register(plate);

    assertTrue(
        data.registerUnlessOccupied(
                Optional.empty(), entry(InteractionType.RIGHT_CLICK, "Second door"))
            .isEmpty());
    assertTrue(
        data.registerUnlessOccupied(
                Optional.of(plate.eventType()),
                plate.withEdits(InteractionType.RIGHT_CLICK, "Moved plate"))
            .isEmpty());

    assertEquals(door, data.getInteraction(TARGET_ID, door.eventType()));
    assertEquals(plate, data.getInteraction(TARGET_ID, plate.eventType()));
  }
}
