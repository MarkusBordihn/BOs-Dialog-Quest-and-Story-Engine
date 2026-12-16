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

import de.markusbordihn.dialogqueststoryengine.client.screen.ui.BaseScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.Panel;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.color.ColorPalette;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.Label;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectBox;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.SelectOption;
import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.TextInput;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;

final class EditorFieldPanel extends Panel {

  private static final int FIRST_ROW_Y = 4;
  private static final int ROW_HEIGHT = 18;
  private static final int INPUT_X = 86;
  private static final int INPUT_HEIGHT = 14;
  private static final int INPUT_MARGIN = 90;

  private final BaseScreen screen;
  private final Runnable onChange;
  private final String emptyHintKey;
  private EditorField firstField;
  private EditorField secondField;
  private Supplier<String> firstControl;
  private Supplier<String> secondControl;
  private String firstDraft = "";
  private String secondDraft = "";

  EditorFieldPanel(BaseScreen screen, int height, String emptyHintKey, Runnable onChange) {
    super(0, 0, 0, height);
    this.screen = screen;
    this.emptyHintKey = emptyHintKey;
    this.onChange = onChange;
  }

  void showFields(
      EditorField firstField, EditorField secondField, String firstValue, String secondValue) {
    this.firstField = firstField;
    this.secondField = secondField;
    this.firstControl = null;
    this.secondControl = null;
    this.firstDraft = firstValue;
    this.secondDraft = secondValue;
  }

  String firstValue() {
    return this.firstControl != null ? this.firstControl.get() : this.firstDraft;
  }

  String secondValue() {
    return this.secondControl != null ? this.secondControl.get() : this.secondDraft;
  }

  @Override
  protected void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    fillRect(
        graphics,
        this.getX(),
        this.getY(),
        this.getWidth(),
        this.getHeight(),
        ColorPalette.current().background());
  }

  @Override
  protected void addWidgets() {
    this.firstDraft = this.firstValue();
    this.secondDraft = this.secondValue();
    int row = FIRST_ROW_Y;
    if (this.firstField == null && this.secondField == null) {
      if (this.emptyHintKey != null) {
        this.addLabel(this.emptyHintKey, row);
      }
      return;
    }

    if (this.firstField != null) {
      this.firstControl = this.addField(this.firstField, this.firstDraft, row);
      row += ROW_HEIGHT;
    }
    if (this.secondField != null) {
      this.secondControl = this.addField(this.secondField, this.secondDraft, row);
    }
  }

  private void addLabel(String labelKey, int row) {
    this.addWidget(new Label(4, row, labelKey, 0, ScaledText.SCALE_SMALL, Label.Alignment.LEFT));
  }

  private Supplier<String> addField(EditorField field, String value, int row) {
    this.addLabel(field.labelKey(), row + 3);
    int inputWidth = this.getWidth() - INPUT_MARGIN;
    List<String> availableIds = field.reference().availableIds();
    if (!availableIds.isEmpty()) {
      SelectBox<String> select =
          new SelectBox<>(
              INPUT_X,
              row,
              inputWidth,
              INPUT_HEIGHT,
              availableIds.stream().map(id -> SelectOption.of(id, id)).toList(),
              selectedId -> this.onChange.run(),
              this.screen::openOverlay,
              this.screen::closeOverlay);
      select.setSearchable(true);
      select.selectByValue(value);
      this.addWidget(select);
      return () -> Objects.requireNonNullElse(select.getSelectedValue(), "");
    }

    TextInput input =
        new TextInput(INPUT_X, row, inputWidth, INPUT_HEIGHT, text -> this.onChange.run());
    input.setSuggestion(field.suggestion());
    input.setMaxLength(field.maxLength());
    input.setValue(value);
    this.addWidget(input);
    return () -> input.getValue().trim();
  }
}
