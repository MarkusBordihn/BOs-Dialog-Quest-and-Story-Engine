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

package de.markusbordihn.dialogqueststoryengine.client.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SelectableInteractionTypesTest {

  private static final InteractionEntry BLOCK = template(TargetKind.BLOCK);
  private static final InteractionEntry ENTITY = template(TargetKind.ENTITY);

  private static InteractionEntry template(TargetKind targetKind) {
    return InteractionEntry.createTemplate(
        new UUID(0, targetKind.ordinal()),
        targetKind,
        BlockPos.ZERO,
        new ResourceLocation("minecraft", "overworld"));
  }

  @AfterEach
  void clearEntries() {
    InteractionClientData.apply(true, List.of());
  }

  @Test
  void onlyTypesThatWorkOnTheTargetAreOffered() {
    assertEquals(
        List.of(InteractionType.RIGHT_CLICK), SelectableInteractionTypes.forNewEntry(ENTITY, false));
    assertEquals(
        List.of(InteractionType.RIGHT_CLICK, InteractionType.STEP_ON),
        SelectableInteractionTypes.forNewEntry(BLOCK, false));
    assertEquals(
        List.of(InteractionType.values()), SelectableInteractionTypes.forNewEntry(BLOCK, true));
  }

  @Test
  void usedTypesAreNotOfferedForNewEntries() {
    InteractionClientData.apply(true, List.of(BLOCK, ENTITY));

    assertEquals(
        List.of(InteractionType.STEP_ON), SelectableInteractionTypes.forNewEntry(BLOCK, false));
    assertEquals(List.of(), SelectableInteractionTypes.forNewEntry(ENTITY, false));
  }

  @Test
  void savedEntriesKeepTheirOwnTypeButNotTheTypesOfOthers() {
    InteractionEntry stepEntry = BLOCK.withEdits(InteractionType.STEP_ON, "Plate");
    InteractionClientData.apply(true, List.of(BLOCK, stepEntry));

    assertEquals(
        List.of(InteractionType.STEP_ON),
        SelectableInteractionTypes.forSavedEntry(stepEntry, false));
  }

  @Test
  void savedTypesThatDoNotFitTheTargetStayVisible() {
    InteractionEntry entry = ENTITY.withEdits(InteractionType.STEP_ON, "Old");
    InteractionClientData.apply(true, List.of(entry));

    assertEquals(
        List.of(InteractionType.RIGHT_CLICK, InteractionType.STEP_ON),
        SelectableInteractionTypes.forSavedEntry(entry, false));
  }
}
