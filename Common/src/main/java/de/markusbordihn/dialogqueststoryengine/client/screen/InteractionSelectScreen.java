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

import de.markusbordihn.dialogqueststoryengine.client.interaction.InteractionClientData;
import de.markusbordihn.dialogqueststoryengine.client.interaction.InteractionTypeLabel;
import de.markusbordihn.dialogqueststoryengine.client.interaction.SelectableInteractionTypes;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.color.ColorPalette;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ListPanel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextButton;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class InteractionSelectScreen extends BaseScreen {

  private final InteractionEntry template;
  private final String targetLabel;
  private List<InteractionEntry> entries = List.of();
  private int shownRevision;

  public InteractionSelectScreen(
      InteractionEntry template, List<BreadcrumbBar.Segment> ancestors, String targetLabel) {
    this.template = template;
    this.targetLabel = targetLabel;
    this.setBreadcrumb(ancestors, targetLabel);
  }

  private static String nameOf(InteractionEntry entry) {
    String label = entry.label().isEmpty() ? "(no label)" : entry.label();
    return InteractionTypeLabel.of(entry.interactionType()) + " - " + label;
  }

  @Override
  protected Component getTitle() {
    return TextComponent.ofKey("screen.dialog_quest_and_story_engine.interaction_select");
  }

  @Override
  public void onScreenInit(int screenWidth, int screenHeight) {
    this.showEntries();
  }

  @Override
  public void tick() {
    super.tick();
    if (this.shownRevision != InteractionClientData.revision()) {
      this.showEntries();
    }
  }

  private void showEntries() {
    this.shownRevision = InteractionClientData.revision();
    this.entries = InteractionClientData.getEntries(this.template.targetId());
    this.setSizeCentered(260, Math.min(this.entries.size() * 22 + 70, 220));
    this.refreshWidgets();
  }

  @Override
  protected void addWidgets() {
    int innerWidth = this.getInnerWidth();
    int listHeight = this.getInnerHeight() - 28;
    ListPanel<InteractionEntry> listPanel = new ListPanel<>(0, 0, innerWidth, listHeight);
    listPanel.setEntryHeight(20);
    listPanel.setEntryRenderer(this::renderEntry);
    listPanel.setEntryName(InteractionSelectScreen::nameOf);
    listPanel.setOnSelect(entry -> this.openConfig(entry, false));
    listPanel.setItems(this.entries);
    this.addWidget(listPanel);

    int buttonWidth = 120;
    TextButton newInteractionButton =
        new TextButton(
            (innerWidth - buttonWidth) / 2,
            listHeight + 4,
            buttonWidth,
            20,
            "button.new_interaction",
            button -> this.openConfig(this.template, true));
    if (SelectableInteractionTypes.forNewEntry(this.template).isEmpty()) {
      newInteractionButton.setActive(false);
      newInteractionButton.setTooltip(
          TextComponent.of("interaction.all_types_used").getString());
    }
    this.addWidget(newInteractionButton);
  }

  private void openConfig(InteractionEntry entry, boolean isNew) {
    new InteractionConfigScreen(entry, isNew, this.buildChildAncestors(this.targetLabel))
        .openScreen();
  }

  private void renderEntry(
      GuiGraphics graphics,
      Font font,
      InteractionEntry entry,
      int index,
      int x,
      int y,
      int width,
      int height,
      ColorPalette palette) {
    ScaledText.draw(
        graphics, font, nameOf(entry), x, y + 3, palette.onSurface(), ScaledText.SCALE_SMALL);
  }
}
