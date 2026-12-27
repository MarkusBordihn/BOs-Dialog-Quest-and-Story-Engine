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

package de.markusbordihn.dialogqueststoryengine.server;

import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.editor.DialogSummary;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.EditorContentMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SyncInteractionDataMessage;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class EditorContentSync {

  private EditorContentSync() {}

  public static void send(ServerPlayer player) {
    List<DialogSummary> dialogs =
        DialogContentRegistry.all().stream()
            .map(DialogSummary::of)
            .sorted(Comparator.comparing(DialogSummary::id))
            .toList();
    List<QuestSummary> quests =
        QuestContentRegistry.all().stream()
            .map(QuestSummary::of)
            .sorted(Comparator.comparing(QuestSummary::id))
            .toList();
    List<ResourceLocation> interactiveStories =
        InteractiveStoryContentRegistry.all().stream()
            .map(InteractiveStoryDefinition::id)
            .sorted()
            .toList();
    for (EditorContentMessage message :
        EditorContentMessage.paged(dialogs, quests, interactiveStories)) {
      NetworkHandlerManager.sendToPlayer(player, message);
    }
    sendInteractions(player);
  }

  public static void sendInteractions(ServerPlayer player) {
    for (SyncInteractionDataMessage message :
        SyncInteractionDataMessage.paged(
            InteractionSavedData.get(player.server).getAllEntries())) {
      NetworkHandlerManager.sendToPlayer(player, message);
    }
  }
}
