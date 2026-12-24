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

package de.markusbordihn.dialogqueststoryengine.client.screen;

import de.markusbordihn.dialogqueststoryengine.data.editor.DialogSummary;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class EditorContentClientData {

  private static final List<DialogSummary> dialogs = new ArrayList<>();
  private static final List<QuestSummary> quests = new ArrayList<>();
  private static final List<ResourceLocation> interactiveStories = new ArrayList<>();

  private EditorContentClientData() {}

  public static synchronized void apply(
      boolean reset,
      List<DialogSummary> dialogPage,
      List<QuestSummary> questPage,
      List<ResourceLocation> interactiveStoryPage) {
    if (reset) {
      dialogs.clear();
      quests.clear();
      interactiveStories.clear();
    }
    dialogs.addAll(dialogPage);
    quests.addAll(questPage);
    interactiveStories.addAll(interactiveStoryPage);
  }

  public static synchronized List<ResourceLocation> interactiveStories() {
    return List.copyOf(interactiveStories);
  }

  public static synchronized List<DialogSummary> dialogs() {
    return List.copyOf(dialogs);
  }

  public static synchronized List<QuestSummary> quests() {
    return List.copyOf(quests);
  }
}
