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

package de.markusbordihn.dialogqueststoryengine.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DialogChoiceMemoryTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "intro");
  private static final String NODE_ID = "start";

  private static DialogChoiceDefinition choice(String id, boolean once) {
    return new DialogChoiceDefinition(
        id,
        "label." + id,
        ConditionGroup.ALWAYS_TRUE,
        ActionList.EMPTY,
        Optional.empty(),
        false,
        once);
  }

  @Test
  void onceChoice_isHidden_afterSelection() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    DialogChoiceDefinition onceChoice = choice("ask", true);
    DialogChoiceDefinition repeatableChoice = choice("bye", false);
    List<DialogChoiceDefinition> choices = List.of(onceChoice, repeatableChoice);

    assertEquals(2, DialogChoiceMemory.available(playerState, DIALOG_ID, NODE_ID, choices).size());

    DialogChoiceMemory.recordSelection(playerState, DIALOG_ID, NODE_ID, onceChoice);
    DialogChoiceMemory.recordSelection(playerState, DIALOG_ID, NODE_ID, repeatableChoice);

    assertTrue(DialogChoiceMemory.isUnavailable(playerState, DIALOG_ID, NODE_ID, onceChoice));
    assertFalse(
        DialogChoiceMemory.isUnavailable(playerState, DIALOG_ID, NODE_ID, repeatableChoice));
    assertEquals(
        List.of(repeatableChoice),
        DialogChoiceMemory.available(playerState, DIALOG_ID, NODE_ID, choices));
  }
}
