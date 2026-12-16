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

import de.markusbordihn.dialogqueststoryengine.client.screen.editor.ActionEditorScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Label;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectBox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectOption;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Separator;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextButton;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextInput;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.RemoveInteractionMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SaveInteractionMessage;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class InteractionConfigScreen extends BaseScreen {

  private static final int FIELD_X = 70;
  private static final int ROW_HEIGHT = 22;

  private final boolean isNew;
  private InteractionEntry entry;
  private String editLabel;
  private InteractionType editType;

  private TextInput labelInput;
  private SelectBox<InteractionType> typeSelect;
  private TextButton saveButton;
  private TextButton cancelButton;

  public InteractionConfigScreen(
      InteractionEntry entry,
      boolean isNew,
      List<BreadcrumbBar.Segment> ancestors,
      String currentLabel) {
    this.entry = entry;
    this.isNew = isNew;
    this.editLabel = entry.label();
    this.editType = entry.interactionType();
    this.setBreadcrumb(ancestors, currentLabel);
  }

  public InteractionConfigScreen(
      InteractionEntry entry, boolean isNew, List<BreadcrumbBar.Segment> ancestors) {
    this(entry, isNew, ancestors, targetContextLabel(entry));
  }

  public InteractionConfigScreen(InteractionEntry entry, boolean isNew) {
    this(entry, isNew, List.of());
  }

  public static String targetContextLabel(InteractionEntry entry) {
    if (entry.targetKind() == TargetKind.ENTITY) {
      String shortId = entry.targetId() != null ? entry.targetId().toString().substring(0, 8) : "?";
      return "Entity (" + shortId + ")";
    }

    String kindName = entry.targetKind() == TargetKind.BLOCK_ENTITY ? "Block Entity" : "Block";
    return entry.blockPos() != null
        ? kindName + " (" + entry.blockPos().toShortString() + ")"
        : kindName;
  }

  public static void openWithData(InteractionEntry entry, boolean isNew) {
    openWithData(entry, isNew, List.of());
  }

  public static void openWithData(
      InteractionEntry entry, boolean isNew, List<BreadcrumbBar.Segment> ancestors) {
    Minecraft minecraft = Minecraft.getInstance();
    minecraft.execute(
        () -> {
          if (minecraft.screen instanceof BaseScreen.ScreenWrapper) {
            return;
          }
          InteractionConfigScreen screen = new InteractionConfigScreen(entry, isNew, ancestors);
          screen.openScreen();
        });
  }

  @Override
  protected Component getTitle() {
    return TextComponent.ofKey("screen.dialog_quest_and_story_engine.interaction_config");
  }

  @Override
  public void onScreenInit(int screenWidth, int screenHeight) {
    this.setSizeCentered(320, 220);
    this.refreshWidgets();
  }

  @Override
  protected void addWidgets() {
    int row = this.addEditableRows();
    row = this.addTargetRows(row);
    this.addWidget(new Separator(0, row, this.getInnerWidth(), true));
    row += 6;
    this.addWidget(
        new TextButton(
            0,
            row,
            Math.min(this.getInnerWidth(), 160),
            20,
            "button.edit_actions",
            button -> this.openActionEditor()));
    this.addFooterButtons(row + 28);
    this.updateButtonStates();
  }

  private int addEditableRows() {
    int fieldWidth = this.getInnerWidth() - FIELD_X - 10;
    this.addLabel(0, 0, "field.label");
    this.labelInput =
        new TextInput(
            FIELD_X,
            0,
            fieldWidth,
            16,
            value -> {
              this.editLabel = value;
              this.updateButtonStates();
            });
    this.labelInput.setValue(this.editLabel);
    this.labelInput.setMaxLength(128);
    this.addWidget(this.labelInput);

    this.addLabel(0, ROW_HEIGHT, "field.type");
    this.typeSelect =
        new SelectBox<>(
            FIELD_X,
            ROW_HEIGHT,
            Math.min(fieldWidth, 120),
            16,
            Arrays.stream(InteractionType.values())
                .map(interactionType -> SelectOption.of(interactionType.name(), interactionType))
                .toList(),
            type -> {
              this.editType = type;
              this.updateButtonStates();
            },
            this::openOverlay,
            this::closeOverlay);
    this.typeSelect.selectByValue(this.editType);
    this.addWidget(this.typeSelect);
    return ROW_HEIGHT * 2;
  }

  private int addTargetRows(int firstRow) {
    int row = this.addInfoRow(firstRow, "field.target", this.entry.targetKind().name());
    if (this.entry.blockPos() != null) {
      row = this.addInfoRow(row, "field.position", this.entry.blockPos().toShortString());
    }
    return this.addInfoRow(row, "field.dimension", this.entry.dimension().toString());
  }

  private int addInfoRow(int row, String labelKey, String value) {
    this.addLabel(0, row, labelKey);
    this.addLabel(FIELD_X, row, value);
    return row + ROW_HEIGHT;
  }

  private void addLabel(int column, int row, String text) {
    this.addWidget(
        new Label(column, row + 4, text, 0, ScaledText.SCALE_SMALL, Label.Alignment.LEFT));
  }

  private void addFooterButtons(int row) {
    int buttonWidth = 70;
    int buttonSpacing = 8;
    int buttonCount = this.isNew ? 2 : 3;
    int totalButtonWidth = buttonWidth * buttonCount + buttonSpacing * (buttonCount - 1);
    int buttonStartX = (this.getInnerWidth() - totalButtonWidth) / 2;

    this.saveButton =
        new TextButton(
            buttonStartX, row, buttonWidth, 20, "button.save", button -> this.saveAndClose());
    this.addWidget(this.saveButton);
    this.cancelButton =
        new TextButton(
            buttonStartX + buttonWidth + buttonSpacing,
            row,
            buttonWidth,
            20,
            "button.cancel",
            button -> this.closeScreen());
    this.addWidget(this.cancelButton);
    if (!this.isNew) {
      this.addWidget(
          new TextButton(
              buttonStartX + (buttonWidth + buttonSpacing) * 2,
              row,
              buttonWidth,
              20,
              "button.remove",
              button -> this.removeAndClose()));
    }
  }

  private void openActionEditor() {
    new ActionEditorScreen(
            this.entry, this.buildChildAncestors(), updatedEntry -> this.entry = updatedEntry)
        .openScreen();
  }

  private void removeAndClose() {
    NetworkHandlerManager.sendToServer(new RemoveInteractionMessage(this.entry));
    this.closeScreen();
  }

  private void saveAndClose() {
    if (!this.isNew && !this.hasUnsavedChanges()) {
      return;
    }

    String label = this.labelInput.getValue();
    if (label.isEmpty()) {
      label = this.editLabel;
    }
    InteractionEntry updatedEntry = this.entry.withEdits(this.editType, label);
    NetworkHandlerManager.sendToServer(
        new SaveInteractionMessage(this.entry.eventType(), updatedEntry));
    this.closeScreen();
  }

  private boolean hasUnsavedChanges() {
    String label = this.labelInput != null ? this.labelInput.getValue() : this.editLabel;
    return this.isNew
        || !this.entry.label().equals(label)
        || this.entry.interactionType() != this.editType;
  }

  private void updateButtonStates() {
    boolean hasUnsavedChanges = this.hasUnsavedChanges();
    if (this.saveButton != null) {
      this.saveButton.setActive(hasUnsavedChanges);
    }
    if (this.cancelButton != null) {
      this.cancelButton.setActive(hasUnsavedChanges);
    }
  }

  @Override
  public void tick() {
    super.tick();
    this.updateButtonStates();
  }
}
