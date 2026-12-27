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

package de.markusbordihn.dialogqueststoryengine.interaction;

import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

public final class MissingActionContent {

  private MissingActionContent() {}

  public static Optional<String> find(ActionDataEntry action) {
    return switch (action.type()) {
      case OPEN_DIALOG -> missing("dialog", action.dialogId(), DialogContentRegistry::get);
      case OPEN_INTERACTIVE_STORY ->
          missing("interactive story", action.storyId(), InteractiveStoryContentRegistry::get);
      case START_QUEST, COMPLETE_QUEST, FAIL_QUEST, ADVANCE_QUEST_STEP ->
          missing("quest", action.questId(), QuestContentRegistry::get);
      default -> Optional.empty();
    };
  }

  private static Optional<String> missing(
      String contentName,
      ResourceLocation contentId,
      Function<ResourceLocation, Optional<?>> registry) {
    if (contentId == null || registry.apply(contentId).isPresent()) {
      return Optional.empty();
    }

    return Optional.of(contentName + " not found: " + contentId);
  }
}
