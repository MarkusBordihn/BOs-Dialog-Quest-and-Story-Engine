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

import de.markusbordihn.dialogqueststoryengine.client.holopad.ClientStoryOpener;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ColumnListPanel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.data.story.StoryEntry;
import de.markusbordihn.dialogqueststoryengine.story.entry.StoryEntryClientRegistry;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class StoryOverviewScreen extends ContentOverviewScreen<StoryEntry> {

  public StoryOverviewScreen(List<BreadcrumbBar.Segment> ancestors) {
    super(ancestors, "Stories");
  }

  public static void open(List<BreadcrumbBar.Segment> ancestors) {
    Minecraft.getInstance().execute(() -> new StoryOverviewScreen(ancestors).openScreen());
  }

  @Override
  protected Component getTitle() {
    return TextComponent.ofKey("screen.dialog_quest_and_story_engine.story_overview");
  }

  @Override
  protected void addColumns(ColumnListPanel<StoryEntry> table) {
    table.addColumn("column.id", 0.75f);
    table.addColumn("column.type", 0.25f);
  }

  @Override
  protected List<StoryEntry> entries() {
    return StoryEntryClientRegistry.ids().stream()
        .map(id -> StoryEntryClientRegistry.get(id).orElseThrow())
        .toList();
  }

  @Override
  protected ResourceLocation idOf(StoryEntry story) {
    return story.id();
  }

  @Override
  protected List<String> cellsOf(StoryEntry story) {
    return List.of(story.id().toString(), story.type().name());
  }

  @Override
  protected String runButtonKey() {
    return "button.open";
  }

  @Override
  protected void run(StoryEntry story) {
    ClientStoryOpener.open(story.id());
  }
}
