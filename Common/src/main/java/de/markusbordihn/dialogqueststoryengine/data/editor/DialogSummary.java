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

package de.markusbordihn.dialogqueststoryengine.data.editor;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record DialogSummary(ResourceLocation id, String startNode, int nodeCount) {

  public static DialogSummary of(DialogDefinition definition) {
    return new DialogSummary(definition.id(), definition.startNode(), definition.nodes().size());
  }

  public static DialogSummary read(FriendlyByteBuf buffer) {
    return new DialogSummary(buffer.readResourceLocation(), buffer.readUtf(), buffer.readVarInt());
  }

  public void write(FriendlyByteBuf buffer) {
    buffer.writeResourceLocation(this.id);
    buffer.writeUtf(this.startNode);
    buffer.writeVarInt(this.nodeCount);
  }
}
