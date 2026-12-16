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

public record ClientMarker(
    ResourceLocation id,
    ResourceLocation itemId,
    MarkerTarget target,
    MarkerAppearance appearance,
    Optional<MarkerStatusText> statusText) {

  public void writeToBuffer(FriendlyByteBuf buffer) {
    buffer.writeResourceLocation(this.id);
    buffer.writeResourceLocation(this.itemId);
    this.target.writeToBuffer(buffer);
    this.appearance.writeToBuffer(buffer);
    buffer.writeBoolean(this.statusText.isPresent());
    this.statusText.ifPresent(text -> text.writeToBuffer(buffer));
  }

  public static ClientMarker readFromBuffer(FriendlyByteBuf buffer) {
    ResourceLocation id = buffer.readResourceLocation();
    ResourceLocation itemId = buffer.readResourceLocation();
    MarkerTarget target = MarkerTarget.readFromBuffer(buffer);
    MarkerAppearance appearance = MarkerAppearance.readFromBuffer(buffer);
    Optional<MarkerStatusText> statusText =
        buffer.readBoolean()
            ? Optional.of(MarkerStatusText.readFromBuffer(buffer))
            : Optional.empty();
    return new ClientMarker(id, itemId, target, appearance, statusText);
  }
}
