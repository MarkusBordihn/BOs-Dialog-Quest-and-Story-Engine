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

package de.markusbordihn.dialogqueststoryengine.data.marker;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record MarkerStatusText(
    boolean literal,
    String value,
    Optional<ResourceLocation> questId,
    Optional<String> stepId,
    int color) {

  public static final int CLIENT_DEFAULT_COLOR = 0;
  public static final String PLACEHOLDER_CURRENT = "{current}";
  public static final String PLACEHOLDER_REQUIRED = "{required}";

  public void writeToBuffer(FriendlyByteBuf buffer) {
    buffer.writeBoolean(this.literal);
    buffer.writeUtf(this.value);
    buffer.writeBoolean(this.questId.isPresent());
    this.questId.ifPresent(buffer::writeResourceLocation);
    buffer.writeBoolean(this.stepId.isPresent());
    this.stepId.ifPresent(buffer::writeUtf);
    buffer.writeInt(this.color);
  }

  public static MarkerStatusText readFromBuffer(FriendlyByteBuf buffer) {
    boolean literal = buffer.readBoolean();
    String value = buffer.readUtf();
    Optional<ResourceLocation> questId =
        buffer.readBoolean() ? Optional.of(buffer.readResourceLocation()) : Optional.empty();
    Optional<String> stepId =
        buffer.readBoolean() ? Optional.of(buffer.readUtf()) : Optional.empty();
    int color = buffer.readInt();
    return new MarkerStatusText(literal, value, questId, stepId, color);
  }
}
