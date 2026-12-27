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
import de.markusbordihn.dialogqueststoryengine.data.editor.DialogSummary;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class DialogOverviewScreen extends ContentOverviewScreen<DialogSummary> {

  public DialogOverviewScreen(List<BreadcrumbBar.Segment> ancestors) {
    super(ancestors, "Dialogs");
  }

  public static void open(List<BreadcrumbBar.Segment> ancestors) {
    Minecraft.getInstance().execute(() -> new DialogOverviewScreen(ancestors).openScreen());
  }

  @Override
  protected Component getTitle() {
    return TextComponent.ofKey("screen.dialog_quest_and_story_engine.dialog_overview");
  }

  @Override
  protected void addColumns(ColumnListPanel<DialogSummary> table) {
    table.addColumn("column.id", 0.5f);
    table.addColumn("column.start_node", 0.3f);
    table.addColumn("column.nodes", 0.2f);
  }

  @Override
  protected List<DialogSummary> entries() {
    return EditorContentClientData.dialogs();
  }

  @Override
  protected ResourceLocation idOf(DialogSummary dialog) {
    return dialog.id();
  }

  @Override
  protected List<String> cellsOf(DialogSummary dialog) {
    return List.of(
        dialog.id().toString(), dialog.startNode(), String.valueOf(dialog.nodeCount()));
  }

  @Override
  protected String runButtonKey() {
    return "button.open";
  }

  @Override
  protected void run(DialogSummary dialog) {
    ClientCommandSender.send("dqse dialog open " + dialog.id());
  }
}
