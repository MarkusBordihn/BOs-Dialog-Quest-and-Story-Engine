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

import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ColumnListPanel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.data.editor.QuestSummary;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class QuestOverviewScreen extends ContentOverviewScreen<QuestSummary> {

  public QuestOverviewScreen(List<BreadcrumbBar.Segment> ancestors) {
    super(ancestors, "Quests");
  }

  public static void open(List<BreadcrumbBar.Segment> ancestors) {
    Minecraft.getInstance().execute(() -> new QuestOverviewScreen(ancestors).openScreen());
  }

  @Override
  protected Component getTitle() {
    return TextComponent.ofKey("screen.dialog_quest_and_story_engine.quest_overview");
  }

  @Override
  protected void addColumns(ColumnListPanel<QuestSummary> table) {
    table.addColumn("column.id", 0.5f);
    table.addColumn("column.title_key", 0.35f);
    table.addColumn("column.rewards", 0.15f);
  }

  @Override
  protected List<QuestSummary> entries() {
    return EditorContentClientData.quests();
  }

  @Override
  protected ResourceLocation idOf(QuestSummary quest) {
    return quest.id();
  }

  @Override
  protected List<String> cellsOf(QuestSummary quest) {
    return List.of(
        quest.id().toString(),
        I18n.get(quest.titleKey()),
        String.valueOf(quest.rewardCount()));
  }

  @Override
  protected String runButtonKey() {
    return "button.start_quest";
  }

  @Override
  protected void run(QuestSummary quest) {
    ClientCommandSender.send("dqse quest start " + quest.id());
  }
}
