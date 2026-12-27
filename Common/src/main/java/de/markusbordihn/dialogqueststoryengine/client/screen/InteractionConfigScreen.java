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
import de.markusbordihn.dialogqueststoryengine.client.screen.editor.ActionEditorScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ConfirmModal;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Label;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectBox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectOption;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Separator;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextButton;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextInput;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.RemoveInteractionMessage;
import de.markusbordihn.dialogqueststoryengine.network.message.SaveInteractionMessage;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class InteractionConfigScreen extends BaseScreen {

  private static final int FIELD_X = 70;
  private static final int ROW_HEIGHT = 22;

  private boolean isNew;
  private InteractionEntry entry;
  private String editLabel;
  private InteractionType editType;
  private List<InteractionType> selectableTypes = List.of();
  private int shownRevision;

  private SelectBox<InteractionType> typeSelect;
  private TextButton newInteractionButton;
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
    Minecraft minecraft = Minecraft.getInstance();
    minecraft.execute(
        () -> {
          if (minecraft.screen instanceof BaseScreen.ScreenWrapper) {
            return;
          }
          InteractionConfigScreen screen = new InteractionConfigScreen(entry, isNew, List.of());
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
    int buttonWidth = (this.getInnerWidth() - 8) / 2;
    this.addWidget(
        new TextButton(
            0, row, buttonWidth, 20, "button.edit_actions", button -> this.openActionEditor()));
    this.newInteractionButton = null;
    if (!this.isNew) {
      this.newInteractionButton =
          new TextButton(
              buttonWidth + 8,
              row,
              buttonWidth,
              20,
              "button.new_interaction",
              button -> this.openNewInteraction());
      this.addWidget(this.newInteractionButton);
    }
    this.addFooterButtons(row + 28);
    this.updateSelectableTypes();
    this.updateButtonStates();
  }

  private InteractionEntry createTemplate() {
    return InteractionEntry.createTemplate(
        this.entry.targetId(),
        this.entry.targetKind(),
        this.entry.blockPos(),
        this.entry.dimension());
  }

  private void updateSelectableTypes() {
    this.shownRevision = InteractionClientData.revision();
    this.selectableTypes =
        this.isNew
            ? SelectableInteractionTypes.forNewEntry(this.entry)
            : SelectableInteractionTypes.forSavedEntry(this.entry);
    if (this.isNew
        && !this.selectableTypes.isEmpty()
        && !this.selectableTypes.contains(this.editType)) {
      this.editType = this.selectableTypes.get(0);
      this.entry = this.entry.withEdits(this.editType, this.entry.label());
    }
    this.typeSelect.setOptions(
        this.selectableTypes.stream()
            .map(
                interactionType ->
                    SelectOption.of(InteractionTypeLabel.of(interactionType), interactionType))
            .toList());
    this.typeSelect.selectByValue(this.editType);
    if (this.newInteractionButton != null) {
      boolean hasFreeType = !SelectableInteractionTypes.forNewEntry(this.createTemplate()).isEmpty();
      this.newInteractionButton.setActive(hasFreeType);
      this.newInteractionButton.setTooltip(
          hasFreeType ? null : TextComponent.of("interaction.all_types_used").getString());
    }
  }

  private int addEditableRows() {
    int fieldWidth = this.getInnerWidth() - FIELD_X - 10;
    this.addLabel(0, 0, "field.label");
    TextInput labelInput =
        new TextInput(
            FIELD_X,
            0,
            fieldWidth,
            16,
            value -> {
              this.editLabel = value;
              this.updateButtonStates();
            });
    labelInput.setMaxLength(InteractionEntry.MAXIMUM_LABEL_LENGTH);
    labelInput.setValue(this.editLabel);
    this.addWidget(labelInput);

    this.addLabel(0, ROW_HEIGHT, "field.type");
    this.typeSelect =
        new SelectBox<>(
            FIELD_X,
            ROW_HEIGHT,
            Math.min(fieldWidth, 120),
            16,
            List.of(),
            type -> {
              this.editType = type;
              this.updateButtonStates();
            },
            this::openOverlay,
            this::closeOverlay);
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
              button -> this.confirmRemove()));
    }
  }

  private void openActionEditor() {
    new ActionEditorScreen(
            this.editedEntry(),
            this.savedEventType(),
            this.buildChildAncestors(),
            savedEntry -> {
              this.entry = savedEntry;
              this.isNew = false;
            })
        .openScreen();
  }

  private void openNewInteraction() {
    new InteractionConfigScreen(this.createTemplate(), true, this.buildChildAncestors())
        .openScreen();
  }

  private InteractionEntry editedEntry() {
    return this.entry.withEdits(this.editType, this.editLabel);
  }

  private Optional<InteractionEventType> savedEventType() {
    return this.isNew ? Optional.empty() : Optional.of(this.entry.eventType());
  }

  private void confirmRemove() {
    this.openModal(
        new ConfirmModal(
            this.screenWidth,
            this.screenHeight,
            "confirm.delete_interaction.title",
            "confirm.delete_interaction.message",
            this.entry.label(),
            "button.delete",
            this::removeAndClose,
            this::closeModal));
  }

  private void removeAndClose() {
    this.closeModal();
    NetworkHandlerManager.sendToServer(new RemoveInteractionMessage(this.entry));
    this.closeScreen();
  }

  private void saveAndClose() {
    NetworkHandlerManager.sendToServer(
        new SaveInteractionMessage(this.savedEventType(), this.editedEntry()));
    this.closeScreen();
  }

  @Override
  protected boolean hasUnsavedChanges() {
    return !this.entry.label().equals(this.editLabel)
        || this.entry.interactionType() != this.editType;
  }

  private void updateButtonStates() {
    boolean canSave = this.isNew || this.hasUnsavedChanges();
    if (this.saveButton != null) {
      this.saveButton.setActive(canSave && this.selectableTypes.contains(this.editType));
    }
    if (this.cancelButton != null) {
      this.cancelButton.setActive(canSave);
    }
  }

  @Override
  public void tick() {
    super.tick();
    if (this.shownRevision != InteractionClientData.revision() && !this.hasOverlay()) {
      this.updateSelectableTypes();
    }
    this.updateButtonStates();
  }
}
