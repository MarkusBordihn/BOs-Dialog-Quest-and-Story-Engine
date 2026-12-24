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

package de.markusbordihn.dialogqueststoryengine.client.screen.editor;

import de.markusbordihn.dialogqueststoryengine.client.screen.EditorContentClientData;
import de.markusbordihn.dialogqueststoryengine.story.entry.StoryEntryClientRegistry;
import de.markusbordihn.dialogqueststoryengine.theme.ThemeClientRegistry;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

public enum ReferenceSource {
  NONE,
  STORY,
  INTERACTIVE_STORY,
  DIALOG,
  QUEST,
  THEME,
  ITEM;

  private static List<String> sorted(Collection<ResourceLocation> ids) {
    return ids.stream().map(ResourceLocation::toString).sorted().toList();
  }

  List<String> availableIds() {
    return switch (this) {
      case STORY -> sorted(StoryEntryClientRegistry.ids());
      case INTERACTIVE_STORY -> sorted(EditorContentClientData.interactiveStories());
      case DIALOG ->
          EditorContentClientData.dialogs().stream().map(dialog -> dialog.id().toString()).toList();
      case QUEST ->
          EditorContentClientData.quests().stream().map(quest -> quest.id().toString()).toList();
      case THEME -> sorted(ThemeClientRegistry.ids());
      case ITEM -> sorted(BuiltInRegistries.ITEM.keySet());
      case NONE -> List.of();
    };
  }
}
