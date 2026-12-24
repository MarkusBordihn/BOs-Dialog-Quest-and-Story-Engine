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

package de.markusbordihn.dialogqueststoryengine.content.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DialogMemoryCollisionsTest {

  private static final ResourceLocation FIRST_ID = new ResourceLocation("test", "first");
  private static final ResourceLocation SECOND_ID = new ResourceLocation("test", "second");

  private static DialogDefinition dialog(ResourceLocation id) {
    return new DialogDefinition(
        id,
        1,
        "start",
        Map.of("start", new DialogNodeDefinition("start", "npc", "text", List.of())));
  }

  @Test
  void distinctHashes_reportNothing() {
    assertTrue(
        DialogMemoryCollisions.findCollidingFactKeys(
                List.of(dialog(FIRST_ID), dialog(SECOND_ID)), DialogMemoryKeys.DEFAULT)
            .isEmpty());
  }

  @Test
  void forcedCollision_reportsOnlyTheLaterDialog() {
    DialogMemoryKeys collidingKeys = new DialogMemoryKeys(value -> "same");

    assertEquals(
        Set.of(SECOND_ID),
        DialogMemoryCollisions.findCollidingFactKeys(
                List.of(dialog(SECOND_ID), dialog(FIRST_ID)), collidingKeys)
            .keySet());
  }
}
