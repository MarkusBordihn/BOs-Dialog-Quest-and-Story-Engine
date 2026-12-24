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

package de.markusbordihn.dialogqueststoryengine.data.dialog;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;

public record DialogChoiceDisplayEntry(
    String choiceId, String labelKey, boolean locked, Optional<String> lockReasonKey) {

  public static DialogChoiceDisplayEntry available(String choiceId, String labelKey) {
    return new DialogChoiceDisplayEntry(choiceId, labelKey, false, Optional.empty());
  }

  public static DialogChoiceDisplayEntry locked(
      String choiceId, String labelKey, Optional<String> lockReasonKey) {
    return new DialogChoiceDisplayEntry(choiceId, labelKey, true, lockReasonKey);
  }

  public static DialogChoiceDisplayEntry read(FriendlyByteBuf buffer) {
    return new DialogChoiceDisplayEntry(
        buffer.readUtf(),
        buffer.readUtf(),
        buffer.readBoolean(),
        buffer.readOptional(FriendlyByteBuf::readUtf));
  }

  public void write(FriendlyByteBuf buffer) {
    buffer.writeUtf(this.choiceId);
    buffer.writeUtf(this.labelKey);
    buffer.writeBoolean(this.locked);
    buffer.writeOptional(this.lockReasonKey, FriendlyByteBuf::writeUtf);
  }
}
