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

package de.markusbordihn.dialogqueststoryengine.client.screen.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDisplayEntry;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogPresentation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DialogScreenSessionDataTest {

  private static final UUID SESSION_ID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "intro");

  private static DialogChoiceDisplayEntry choice(String choiceId) {
    return DialogChoiceDisplayEntry.available(choiceId, "label." + choiceId);
  }

  private static DialogSessionData sessionData(
      List<DialogChoiceDisplayEntry> choices, int revision) {
    return new DialogSessionData(
        SESSION_ID,
        DIALOG_ID,
        "npc.name",
        "dialog.text",
        DialogPresentation.EMPTY,
        choices,
        revision);
  }

  @Test
  void choicesAreDefensivelyCopied() {
    List<DialogChoiceDisplayEntry> mutableList = new ArrayList<>(List.of(choice("choice_a")));
    DialogSessionData sessionData = sessionData(mutableList, 1);

    mutableList.add(choice("choice_b"));

    assertEquals(1, sessionData.choices().size());
  }

  @Test
  void choicesAreUnmodifiable() {
    DialogSessionData sessionData = sessionData(List.of(choice("choice_a")), 1);

    assertThrows(
        UnsupportedOperationException.class, () -> sessionData.choices().add(choice("choice_b")));
  }

  @Test
  void onlyDialogsWithoutAnOpenChoiceAreLocked() {
    DialogChoiceDisplayEntry lockedChoice =
        DialogChoiceDisplayEntry.locked("choice_b", "label.choice_b", Optional.empty());

    assertTrue(sessionData(List.of(lockedChoice), 1).hasOnlyLockedChoices());
    assertFalse(
        sessionData(List.of(choice("choice_a"), lockedChoice), 1).hasOnlyLockedChoices());
    assertFalse(sessionData(List.of(), 1).hasOnlyLockedChoices());
  }
}
