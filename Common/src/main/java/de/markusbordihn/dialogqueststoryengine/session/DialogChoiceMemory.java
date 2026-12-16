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

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class DialogChoiceMemory {

  private static final int HASH_BYTES = 8;

  private DialogChoiceMemory() {}

  public static String selectedFactKey(
      ResourceLocation dialogId, String nodeId, String choiceId) {
    return "dqse.internal.dialog."
        + hash(dialogId.toString())
        + ".choice."
        + hash(nodeId + "/" + choiceId)
        + ".selected";
  }

  public static boolean isUnavailable(
      PlayerState playerState,
      ResourceLocation dialogId,
      String nodeId,
      DialogChoiceDefinition choice) {
    return choice.once()
        && playerState.hasFact(
            FactScope.PLAYER, selectedFactKey(dialogId, nodeId, choice.id()));
  }

  public static void recordSelection(
      PlayerState playerState,
      ResourceLocation dialogId,
      String nodeId,
      DialogChoiceDefinition choice) {
    if (choice.once()) {
      playerState.setFact(
          FactScope.PLAYER, selectedFactKey(dialogId, nodeId, choice.id()), FactValue.of(true));
    }
  }

  public static List<DialogChoiceDefinition> available(
      PlayerState playerState,
      ResourceLocation dialogId,
      String nodeId,
      List<DialogChoiceDefinition> choices) {
    return choices.stream()
        .filter(choice -> !isUnavailable(playerState, dialogId, nodeId, choice))
        .toList();
  }

  private static String hash(String value) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, HASH_BYTES);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
