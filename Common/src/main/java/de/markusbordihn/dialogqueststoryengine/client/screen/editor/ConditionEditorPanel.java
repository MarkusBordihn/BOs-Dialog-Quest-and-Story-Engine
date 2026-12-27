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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.Panel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Label;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectBox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectOption;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextComponent;
import java.util.Arrays;
import java.util.List;

final class ConditionEditorPanel extends Panel {

  static final int HEIGHT = 60;

  private static final int SELECT_X = 86;
  private static final int SELECT_MAX_WIDTH = 180;
  private static final int FIELDS_Y = 20;

  private final BaseScreen screen;
  private final Runnable onChange;
  private final EditorFieldPanel fieldPanel;
  private ConditionEditorSpecs.Kind kind = ConditionEditorSpecs.Kind.NONE;
  private String customCondition = "";

  ConditionEditorPanel(BaseScreen screen, Runnable onChange) {
    super(0, 0, 0, HEIGHT);
    this.screen = screen;
    this.onChange = onChange;
    this.fieldPanel = new EditorFieldPanel(screen, HEIGHT - FIELDS_Y, onChange);
    this.fieldPanel.setPosition(0, FIELDS_Y);
    this.setPadding(0);
  }

  void load(String conditionJson) {
    this.kind = ConditionEditorSpecs.kindOf(conditionJson);
    this.customCondition = this.kind == ConditionEditorSpecs.Kind.CUSTOM ? conditionJson : "";
    this.showFields(ConditionEditorSpecs.parse(conditionJson));
  }

  String conditionJson() {
    if (this.kind == ConditionEditorSpecs.Kind.CUSTOM) {
      return this.customCondition;
    }

    return ConditionEditorSpecs.get(this.kind)
        .build()
        .apply(this.fieldPanel.firstValue(), this.fieldPanel.secondValue());
  }

  boolean hasCondition() {
    return this.kind != ConditionEditorSpecs.Kind.NONE;
  }

  boolean isIncomplete() {
    return this.hasCondition() && this.conditionJson().isEmpty();
  }

  void markIncompleteFields() {
    this.fieldPanel.markIncompleteFields(this.isIncomplete());
  }

  private void showFields(JsonObject json) {
    ConditionEditorSpecs.Spec spec = ConditionEditorSpecs.get(this.kind);
    this.fieldPanel.setHint(
        this.kind == ConditionEditorSpecs.Kind.CUSTOM ? "condition.custom.hint" : "");
    this.fieldPanel.showFields(
        spec.field1(), spec.field2(), spec.read1().apply(json), spec.read2().apply(json));
  }

  private List<ConditionEditorSpecs.Kind> selectableKinds() {
    return Arrays.stream(ConditionEditorSpecs.Kind.values())
        .filter(
            option ->
                option != ConditionEditorSpecs.Kind.CUSTOM || !this.customCondition.isEmpty())
        .toList();
  }

  @Override
  protected void addWidgets() {
    this.addWidget(
        new Label(0, 4, "field.condition", 0, ScaledText.SCALE_SMALL, Label.Alignment.LEFT));
    SelectBox<ConditionEditorSpecs.Kind> kindSelect =
        new SelectBox<>(
            SELECT_X,
            0,
            Math.min(this.getWidth() - SELECT_X, SELECT_MAX_WIDTH),
            16,
            this.selectableKinds().stream()
                .map(option -> SelectOption.of(this.labelOf(option), option))
                .toList(),
            selectedKind -> {
              this.selectKind(selectedKind);
              this.fieldPanel.refreshWidgets();
              this.onChange.run();
            },
            this.screen::openOverlay,
            this.screen::closeOverlay);
    kindSelect.selectByValue(this.kind);
    this.addWidget(kindSelect);
    this.fieldPanel.setWidth(this.getWidth());
    this.addWidget(this.fieldPanel);
  }

  private String labelOf(ConditionEditorSpecs.Kind option) {
    return TextComponent.of(option.labelKey()).getString();
  }

  void selectKind(ConditionEditorSpecs.Kind selectedKind) {
    this.kind = selectedKind;
    this.showFields(null);
  }
}
