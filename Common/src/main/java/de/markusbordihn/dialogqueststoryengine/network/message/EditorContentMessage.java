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
import de.markusbordihn.dialogqueststoryengine.client.screen.EditorContentClientData;
import de.markusbordihn.dialogqueststoryengine.data.editor.DialogSummary;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import de.markusbordihn.dialogqueststoryengine.network.NetworkMessageRecord;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record EditorContentMessage(
    boolean reset, List<DialogSummary> dialogs, List<QuestSummary> quests)
    implements NetworkMessageRecord {

  public static final int MAXIMUM_ENTRIES = 256;

  public static final ResourceLocation MESSAGE_ID =
      new ResourceLocation(Constants.MOD_ID, "editor_content");

  public static List<EditorContentMessage> paged(
      List<DialogSummary> dialogs, List<QuestSummary> quests) {
    List<List<DialogSummary>> dialogPages = Lists.partition(dialogs, MAXIMUM_ENTRIES);
    List<List<QuestSummary>> questPages = Lists.partition(quests, MAXIMUM_ENTRIES);
    int pageCount = Math.max(1, Math.max(dialogPages.size(), questPages.size()));

    List<EditorContentMessage> messages = new ArrayList<>(pageCount);
    for (int i = 0; i < pageCount; i++) {
      messages.add(
          new EditorContentMessage(
              i == 0,
              i < dialogPages.size() ? dialogPages.get(i) : List.of(),
              i < questPages.size() ? questPages.get(i) : List.of()));
    }
    return messages;
  }

  public static EditorContentMessage create(FriendlyByteBuf buffer) {
    return new EditorContentMessage(
        buffer.readBoolean(),
        buffer.readCollection(
            FriendlyByteBuf.limitValue(ArrayList::new, MAXIMUM_ENTRIES), DialogSummary::read),
        buffer.readCollection(
            FriendlyByteBuf.limitValue(ArrayList::new, MAXIMUM_ENTRIES), QuestSummary::read));
  }

  @Override
  public void write(FriendlyByteBuf buffer) {
    buffer.writeBoolean(this.reset);
    buffer.writeCollection(this.dialogs, (elementBuffer, dialog) -> dialog.write(elementBuffer));
    buffer.writeCollection(this.quests, (elementBuffer, quest) -> quest.write(elementBuffer));
  }

  @Override
  public ResourceLocation id() {
    return MESSAGE_ID;
  }

  @Override
  public void handleClient() {
    EditorContentClientData.apply(this.reset, this.dialogs, this.quests);
  }
}
