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
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class InteractionSavedDataTest {

  private static final UUID TARGET_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");

  @Test
  void replaceRemovesEntryOfPreviousEventType() {
    InteractionSavedData data = new InteractionSavedData();
    InteractionEntry original =
        InteractionEntry.forBlockInteract(
            TARGET_ID,
            new BlockPos(1, 64, 1),
            TargetKind.BLOCK,
            InteractionType.RIGHT_CLICK,
            "Plate",
            OVERWORLD);
    data.register(original);

    InteractionEntry edited = original.withEdits(InteractionType.STEP_ON, "Plate");
    InteractionEntry saved = data.replace(original.eventType(), edited);

    assertEquals(InteractionEventType.ON_STEP_ON, saved.eventType());
    assertFalse(data.hasInteraction(TARGET_ID, InteractionEventType.ON_BLOCK_INTERACT));
    assertTrue(data.hasInteraction(TARGET_ID, InteractionEventType.ON_STEP_ON));
    assertEquals(1, data.size());
  }
}
