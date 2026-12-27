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

package de.markusbordihn.dialogqueststoryengine.state;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;

public record DialogMemoryKeys(UnaryOperator<String> hash) {

  public static final String INTERNAL_PREFIX = "dqse.internal.";
  public static final String DIALOG_PREFIX = INTERNAL_PREFIX + "dialog.";
  public static final String INTERACTION_ONCE_PREFIX = INTERNAL_PREFIX + "interaction_once.";
  public static final DialogMemoryKeys DEFAULT =
      new DialogMemoryKeys(DialogMemoryKeys::truncatedSha256);

  private static final int HASH_BYTES = 8;

  public String visitedNode(ResourceLocation dialogId, String nodeId) {
    return DIALOG_PREFIX
        + this.hash.apply(dialogId.toString())
        + ".node."
        + this.hash.apply(nodeId)
        + ".visited";
  }

  public String selectedChoice(ResourceLocation dialogId, String nodeId, String choiceId) {
    return DIALOG_PREFIX
        + this.hash.apply(dialogId.toString())
        + ".choice."
        + this.hash.apply(nodeId + "/" + choiceId)
        + ".selected";
  }

  private static String truncatedSha256(String value) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest, 0, HASH_BYTES);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
