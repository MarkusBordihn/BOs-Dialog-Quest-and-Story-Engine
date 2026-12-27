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

import de.markusbordihn.dialogqueststoryengine.client.screen.ClientActionDiagnostics;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.BreadcrumbBar;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Checkbox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ConfirmModal;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Label;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.MessageListModal;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectBox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectOption;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Separator;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextButton;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextInput;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataSet;
import de.markusbordihn.dialogqueststoryengine.data.interaction.ActionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.SaveInteractionMessage;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

public class ActionEditorScreen extends BaseScreen {

  private static final int ROW_HEIGHT = 22;

  private final InteractionEntry entry;
  private final Optional<InteractionEventType> savedEventType;
  private final ActionDataSet editableActionDataSet;
  private final Consumer<InteractionEntry> onSaveCallback;
  private final EditorFieldPanel actionFieldPanel;
  private final ConditionEditorPanel conditionPanel;
  private final TextInput priorityInput;
  private CompoundTag originalActionDataTag;
  private ActionType selectedActionType = ActionType.OPEN_STORY;
  private ActionDataEntry editingAction;
  private ActionDataEntry unchangedDraft;
  private boolean cancelDefaultAction;
  private boolean originalCancelDefaultAction;
  private TextButton addActionButton;
  private TextButton clearDraftButton;
  private TextButton saveButton;
  private TextButton cancelButton;

  public ActionEditorScreen(
      InteractionEntry entry,
      Optional<InteractionEventType> savedEventType,
      List<BreadcrumbBar.Segment> ancestors,
      Consumer<InteractionEntry> onSaveCallback) {
    this.entry = entry;
    this.savedEventType = savedEventType;
    this.editableActionDataSet = entry.actionDataSet().copy();
    this.originalActionDataTag = entry.actionDataSet().save();
    this.cancelDefaultAction = entry.cancelDefaultAction();
    this.originalCancelDefaultAction = entry.cancelDefaultAction();
    this.onSaveCallback = onSaveCallback;
    this.actionFieldPanel =
        new EditorFieldPanel(this, 46, this::updateButtonStates);
    this.actionFieldPanel.setHint("action.default.hint");
    this.conditionPanel = new ConditionEditorPanel(this, this::updateButtonStates);
    this.priorityInput = new TextInput(86, 0, 50, 14, value -> this.updateButtonStates());
    this.priorityInput.setSuggestion("0");
    this.priorityInput.setMaxLength(6);
    this.clearCurrentActionDraft();
    this.setBreadcrumb(ancestors, "Actions");
  }

  @Override
  protected Component getTitle() {
    String eventTypeName = this.entry.eventType().name();
    String shortType = eventTypeName.startsWith("ON_") ? eventTypeName.substring(3) : eventTypeName;
    return TextComponent.of("Action Editor - " + this.entry.label() + " (" + shortType + ")");
  }

  @Override
  public void onScreenInit(int screenWidth, int screenHeight) {
    this.setSizeCentered(380, 340);
    this.refreshWidgets();
  }

  @Override
  protected void addWidgets() {
    int row = this.addDiagnosticsRow(0);
    row = this.addExistingActionRows(row);
    row = this.addActionTypeRow(row);
    row = this.addDraftRows(row);
    row = this.addCancelDefaultRow(row);
    this.addFooterButtons(row);
    this.updateButtonStates();
  }

  private int addDiagnosticsRow(int row) {
    if (!ClientActionDiagnostics.has(this.entry.targetId())) {
      return row;
    }

    int issueCount = ClientActionDiagnostics.get(this.entry.targetId()).size();
    TextButton diagnosticsButton =
        new TextButton(
            this.getInnerWidth() - 110,
            row,
            110,
            16,
            "⚠ " + issueCount + " issues",
            button -> this.openDiagnosticsModal());
    diagnosticsButton.setTooltip(TextComponent.of("diagnostics.tooltip").getString());
    this.addWidget(diagnosticsButton);
    return row + 20;
  }

  private int addExistingActionRows(int firstRow) {
    if (this.editableActionDataSet.entries().isEmpty()) {
      return firstRow;
    }

    int innerWidth = this.getInnerWidth();
    int row = firstRow;
    for (ActionDataEntry action : this.editableActionDataSet.entries()) {
      this.addLabel(ActionSummary.describe(action), row);
      this.addWidget(
          new TextButton(
              innerWidth - 104,
              row,
              52,
              16,
              "button.edit",
              button -> this.requestEditAction(action)));
      this.addWidget(
          new TextButton(
              innerWidth - 50,
              row,
              48,
              16,
              "button.remove",
              button -> this.confirmRemoveAction(action)));
      row += ROW_HEIGHT;
    }
    return this.addSeparator(row);
  }

  private int addActionTypeRow(int row) {
    this.addLabel("field.action_type", row);
    SelectBox<ActionType> actionSelect =
        new SelectBox<>(
            80,
            row,
            Math.min(this.getInnerWidth() - 80, 160),
            16,
            Arrays.stream(ActionType.values())
                .filter(actionType -> actionType != ActionType.NONE)
                .map(actionType -> SelectOption.of(ActionSummary.typeName(actionType), actionType))
                .toList(),
            actionType -> {
              this.editingAction = null;
              this.unchangedDraft = null;
              this.showActionFields(actionType, null);
              this.refreshWidgets();
            },
            this::openOverlay,
            this::closeOverlay);
    actionSelect.selectByValue(this.selectedActionType);
    this.addWidget(actionSelect);
    return row + ROW_HEIGHT + 4;
  }

  private int addDraftRows(int firstRow) {
    int innerWidth = this.getInnerWidth();
    int row = firstRow;
    this.actionFieldPanel.setPosition(0, row);
    this.actionFieldPanel.setWidth(innerWidth);
    this.addWidget(this.actionFieldPanel);
    row += this.actionFieldPanel.getHeight() + 4;

    this.addLabel("field.priority", row);
    this.priorityInput.setPosition(86, row);
    this.addWidget(this.priorityInput);
    row += 20;

    this.conditionPanel.setPosition(0, row);
    this.conditionPanel.setWidth(innerWidth);
    this.addWidget(this.conditionPanel);
    row += ConditionEditorPanel.HEIGHT + 4;

    int buttonWidth = 60;
    int buttonSpacing = 8;
    int buttonStartX = (innerWidth - (buttonWidth * 2 + buttonSpacing)) / 2;
    this.addActionButton =
        new TextButton(
            buttonStartX,
            row,
            buttonWidth,
            16,
            this.editingAction != null ? "button.update" : "button.add",
            button -> this.commitDraft());
    this.addWidget(this.addActionButton);
    this.clearDraftButton =
        new TextButton(
            buttonStartX + buttonWidth + buttonSpacing,
            row,
            buttonWidth,
            16,
            "button.clear",
            button -> {
              this.clearCurrentActionDraft();
              this.refreshWidgets();
            });
    this.addWidget(this.clearDraftButton);
    return row + 24;
  }

  private int addCancelDefaultRow(int firstRow) {
    if (!this.supportsCancelDefault()) {
      return firstRow;
    }

    int row = this.addSeparator(firstRow);
    this.addWidget(
        new Checkbox(
            0,
            row,
            "field.cancel_default_action",
            this.cancelDefaultAction,
            checked -> {
              this.cancelDefaultAction = checked;
              this.updateButtonStates();
            }));
    return row + 20;
  }

  private void addFooterButtons(int firstRow) {
    int row = this.addSeparator(firstRow);
    int buttonWidth = 70;
    int buttonSpacing = 8;
    int buttonStartX = (this.getInnerWidth() - (buttonWidth * 2 + buttonSpacing)) / 2;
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
  }

  private int addSeparator(int row) {
    this.addWidget(new Separator(0, row, this.getInnerWidth(), true));
    return row + 8;
  }

  private void addLabel(String label, int row) {
    this.addWidget(
        new Label(0, row + 4, label, 0, ScaledText.SCALE_SMALL, Label.Alignment.LEFT));
  }

  private void requestEditAction(ActionDataEntry action) {
    if (this.hasDraft()) {
      this.confirmDiscard("confirm.discard_draft.message", () -> this.editAction(action));
      return;
    }

    this.editAction(action);
  }

  private void editAction(ActionDataEntry action) {
    this.editingAction = action;
    this.showActionFields(action.type(), action);
    this.priorityInput.setValue(String.valueOf(action.priority()));
    this.conditionPanel.load(action.condition());
    this.unchangedDraft = this.createDraftAction();
    this.refreshWidgets();
  }

  private void showActionFields(ActionType actionType, ActionDataEntry action) {
    this.selectedActionType = actionType;
    ActionEditorSpecs.Spec spec = ActionEditorSpecs.get(actionType);
    if (spec == null) {
      this.actionFieldPanel.showFields(null, null, "", "");
      return;
    }

    this.actionFieldPanel.showFields(
        spec.field1(),
        spec.field2(),
        action != null ? spec.read1().apply(action) : "",
        action != null ? spec.read2().apply(action) : "");
  }

  private void commitDraft() {
    ActionDataEntry action = this.createDraftAction();
    if (action == null) {
      return;
    }

    if (this.editingAction != null) {
      this.editableActionDataSet.replace(action);
    } else {
      this.editableActionDataSet.add(action);
    }
    this.clearCurrentActionDraft();
    this.refreshWidgets();
  }

  private ActionDataEntry buildAction() {
    ActionEditorSpecs.Spec spec = ActionEditorSpecs.get(this.selectedActionType);
    return spec != null
        ? spec.build()
            .apply(this.actionFieldPanel.firstValue(), this.actionFieldPanel.secondValue())
        : null;
  }

  private ActionDataEntry createDraftAction() {
    ActionDataEntry action = this.buildAction();
    if (action == null || this.conditionPanel.isIncomplete()) {
      return null;
    }

    ActionDataEntry draft =
        this.editingAction != null
            ? new ActionDataEntry(this.editingAction.id(), action.type(), action.data().copy())
            : action;
    return draft.withConditionAndPriority(
        this.conditionPanel.conditionJson(),
        EditorInput.parseInteger(this.priorityInput.getValue(), 0));
  }

  private void saveAndClose() {
    if (this.hasDraft()) {
      this.commitDraft();
    }
    this.persistInteraction();
    this.closeScreen();
  }

  private void persistInteraction() {
    InteractionEntry updatedEntry =
        this.entry.withEdits(
            this.entry.interactionType(),
            this.entry.label(),
            this.editableActionDataSet,
            this.cancelDefaultAction);
    NetworkHandlerManager.sendToServer(
        new SaveInteractionMessage(this.savedEventType, updatedEntry));
    this.onSaveCallback.accept(updatedEntry);
    this.originalActionDataTag = this.editableActionDataSet.save();
    this.originalCancelDefaultAction = this.cancelDefaultAction;
  }

  private void openDiagnosticsModal() {
    MessageListModal modal =
        new MessageListModal(
            this.screenWidth,
            this.screenHeight,
            "diagnostics.title",
            ClientActionDiagnostics.get(this.entry.targetId()),
            this::closeModal);
    this.openModal(modal);
  }

  private void confirmRemoveAction(ActionDataEntry action) {
    ConfirmModal modal =
        new ConfirmModal(
            this.screenWidth,
            this.screenHeight,
            "confirm.delete_action.title",
            "confirm.delete_action.message",
            ActionSummary.describe(action),
            "button.delete",
            () -> {
              this.editableActionDataSet.remove(action.id());
              if (this.editingAction != null && this.editingAction.id().equals(action.id())) {
                this.clearCurrentActionDraft();
              }
              this.closeModal();
              this.refreshWidgets();
            },
            this::closeModal);
    this.openModal(modal);
  }

  @Override
  protected boolean hasUnsavedChanges() {
    return this.hasActionDataChanges()
        || this.hasDraft()
        || this.cancelDefaultAction != this.originalCancelDefaultAction;
  }

  private boolean supportsCancelDefault() {
    return this.entry.eventType() == InteractionEventType.ON_BLOCK_INTERACT
        || this.entry.eventType() == InteractionEventType.ON_ENTITY_INTERACT;
  }

  private boolean hasActionDataChanges() {
    return !this.editableActionDataSet.save().equals(this.originalActionDataTag);
  }

  private boolean hasDraft() {
    if (this.editingAction == null) {
      return !this.actionFieldPanel.isBlank()
          || this.conditionPanel.hasCondition()
          || EditorInput.parseInteger(this.priorityInput.getValue(), 0) != 0;
    }

    ActionDataEntry draft = this.createDraftAction();
    return draft == null || this.unchangedDraft == null
        ? draft != this.unchangedDraft
        : !draft.save().equals(this.unchangedDraft.save());
  }

  private boolean hasRoomForDraft() {
    return this.editingAction != null
        || this.editableActionDataSet.entries().size() < ActionDataSet.MAXIMUM_ACTIONS;
  }

  private void clearCurrentActionDraft() {
    this.editingAction = null;
    this.unchangedDraft = null;
    this.showActionFields(this.selectedActionType, null);
    this.conditionPanel.load("");
    this.priorityInput.setValue("0");
  }

  private void updateButtonStates() {
    boolean hasDraft = this.hasDraft();
    boolean canCommitDraft = this.createDraftAction() != null && this.hasRoomForDraft();
    this.actionFieldPanel.markIncompleteFields(hasDraft && this.buildAction() == null);
    this.conditionPanel.markIncompleteFields();
    if (this.addActionButton != null) {
      this.addActionButton.setActive(canCommitDraft);
    }
    if (this.clearDraftButton != null) {
      this.clearDraftButton.setActive(hasDraft || this.editingAction != null);
    }
    boolean hasUnsavedChanges = this.hasUnsavedChanges();
    if (this.saveButton != null) {
      this.saveButton.setActive(hasUnsavedChanges && (!hasDraft || canCommitDraft));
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
