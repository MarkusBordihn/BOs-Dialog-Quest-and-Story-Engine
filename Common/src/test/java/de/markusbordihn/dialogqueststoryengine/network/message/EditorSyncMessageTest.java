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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.client.interaction.InteractionClientData;
import de.markusbordihn.dialogqueststoryengine.client.screen.EditorContentClientData;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataSet;
import de.markusbordihn.dialogqueststoryengine.data.editor.DialogSummary;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionSource;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class EditorSyncMessageTest {

  private static List<DialogSummary> dialogs(int count) {
    return IntStream.range(0, count)
        .mapToObj(
            index ->
                new DialogSummary(new ResourceLocation("test", "dialog_" + index), "start", index))
        .toList();
  }

  private static List<QuestSummary> quests(int count) {
    return IntStream.range(0, count)
        .mapToObj(
            index ->
                new QuestSummary(new ResourceLocation("test", "quest_" + index), "title", index))
        .toList();
  }

  private static List<ResourceLocation> interactiveStories(int count) {
    return IntStream.range(0, count)
        .mapToObj(index -> new ResourceLocation("test", "interactive_story_" + index))
        .toList();
  }

  private static List<InteractionEntry> interactions(int count) {
    return IntStream.range(0, count)
        .mapToObj(
            index ->
                new InteractionEntry(
                    InteractionSource.values()[0],
                    InteractionEventType.values()[0],
                    new UUID(0, index),
                    TargetKind.BLOCK,
                    InteractionType.values()[0],
                    "label_" + index,
                    new ResourceLocation("minecraft", "overworld"),
                    new BlockPos(index, 64, 0),
                    new ActionDataSet()))
        .toList();
  }

  private static EditorContentMessage transfer(EditorContentMessage message) {
    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    message.write(buffer);
    return EditorContentMessage.create(buffer);
  }

  private static SyncInteractionDataMessage transfer(SyncInteractionDataMessage message) {
    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    message.write(buffer);
    return SyncInteractionDataMessage.create(buffer);
  }

  @Test
  void pagedEditorContentArrivesCompletelyAndReplacesOlderContent() {
    EditorContentClientData.apply(true, dialogs(3), quests(3), interactiveStories(3));
    List<DialogSummary> dialogs = dialogs(EditorContentMessage.MAXIMUM_ENTRIES * 2 + 1);
    List<QuestSummary> quests = quests(5);
    List<ResourceLocation> interactiveStories =
        interactiveStories(EditorContentMessage.MAXIMUM_ENTRIES + 1);

    List<EditorContentMessage> messages =
        EditorContentMessage.paged(dialogs, quests, interactiveStories);
    messages.forEach(message -> transfer(message).handleClient());

    assertEquals(3, messages.size());
    assertEquals(dialogs, EditorContentClientData.dialogs());
    assertEquals(quests, EditorContentClientData.quests());
    assertEquals(interactiveStories, EditorContentClientData.interactiveStories());
  }

  @Test
  void emptyEditorContentStillClearsTheClient() {
    EditorContentClientData.apply(true, dialogs(3), quests(3), interactiveStories(3));

    EditorContentMessage.paged(List.of(), List.of(), List.of())
        .forEach(message -> transfer(message).handleClient());

    assertTrue(EditorContentClientData.dialogs().isEmpty());
    assertTrue(EditorContentClientData.quests().isEmpty());
    assertTrue(EditorContentClientData.interactiveStories().isEmpty());
  }

  @Test
  void pagedInteractionsArriveCompletely() {
    List<InteractionEntry> entries = interactions(SyncInteractionDataMessage.MAXIMUM_ENTRIES + 1);

    List<SyncInteractionDataMessage> messages = SyncInteractionDataMessage.paged(entries);
    messages.forEach(message -> transfer(message).handleClient());

    assertEquals(2, messages.size());
    assertTrue(messages.get(0).reset());
    assertFalse(messages.get(1).reset());
    assertEquals(
        entries.stream().map(InteractionEntry::targetId).toList(),
        InteractionClientData.getEntries().stream().map(InteractionEntry::targetId).toList());
  }

  @Test
  void removingTheLastInteractionClearsTheClient() {
    InteractionClientData.apply(true, interactions(2));

    SyncInteractionDataMessage.paged(List.of())
        .forEach(message -> transfer(message).handleClient());

    assertTrue(InteractionClientData.getEntries().isEmpty());
  }

  @Test
  void oversizedPagesAreRefusedOnRead() {
    EditorContentMessage oversized =
        new EditorContentMessage(
            true, dialogs(EditorContentMessage.MAXIMUM_ENTRIES + 1), List.of(), List.of());

    assertThrows(DecoderException.class, () -> transfer(oversized));
  }
}
