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

package de.markusbordihn.dialogqueststoryengine.network.message;

import com.google.common.collect.Lists;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.client.interaction.InteractionClientData;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.network.NetworkMessageRecord;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record SyncInteractionDataMessage(boolean reset, List<InteractionEntry> entries)
    implements NetworkMessageRecord {

  public static final int MAXIMUM_ENTRIES = 64;

  public static final ResourceLocation MESSAGE_ID =
      ResourceLocation.tryParse(Constants.MOD_ID + ":sync_interaction_data");

  public static List<SyncInteractionDataMessage> paged(List<InteractionEntry> entries) {
    if (entries.isEmpty()) {
      return List.of(new SyncInteractionDataMessage(true, List.of()));
    }

    List<SyncInteractionDataMessage> messages = new ArrayList<>();
    for (List<InteractionEntry> page : Lists.partition(entries, MAXIMUM_ENTRIES)) {
      messages.add(new SyncInteractionDataMessage(messages.isEmpty(), page));
    }
    return messages;
  }

  public static SyncInteractionDataMessage create(FriendlyByteBuf buffer) {
    return new SyncInteractionDataMessage(
        buffer.readBoolean(),
        buffer.readCollection(
            FriendlyByteBuf.limitValue(ArrayList::new, MAXIMUM_ENTRIES),
            InteractionEntry::readFromBuffer));
  }

  @Override
  public void write(FriendlyByteBuf buffer) {
    buffer.writeBoolean(this.reset);
    buffer.writeCollection(
        this.entries, (elementBuffer, entry) -> entry.writeToBuffer(elementBuffer));
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public void handleClient() {
    InteractionClientData.apply(this.reset, this.entries);
  }
}
