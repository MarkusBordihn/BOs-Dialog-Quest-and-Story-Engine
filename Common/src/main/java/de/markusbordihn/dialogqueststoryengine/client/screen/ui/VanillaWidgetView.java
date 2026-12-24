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

package de.markusbordihn.dialogqueststoryengine.client.screen.ui;

import de.markusbordihn.dialogqueststoryengine.client.screen.ui.components.ScaledText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public final class VanillaWidgetView {

  private VanillaWidgetView() {}

  public static AbstractWidget button(Widget widget, Component label) {
    return withStateOf(
        widget,
        Button.builder(label, button -> {})
            .bounds(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight())
            .build());
  }

  public static AbstractWidget checkbox(Widget widget, Component label, boolean checked) {
    return withStateOf(
        widget,
        new Checkbox(
            widget.getX(),
            widget.getY(),
            widget.getWidth(),
            widget.getHeight(),
            label != null ? label : Component.empty(),
            checked));
  }

  public static AbstractWidget editBox(
      Widget widget, String value, int maxLength, boolean focused) {
    EditBox editBox =
        new EditBox(
            Minecraft.getInstance().font,
            widget.getX(),
            widget.getY(),
            widget.getWidth(),
            widget.getHeight(),
            Component.empty());
    editBox.setMaxLength(maxLength);
    editBox.setValue(value);
    editBox.setFocused(focused);
    return withStateOf(widget, editBox);
  }

  public static AbstractWidget text(Widget widget, Component text) {
    return withStateOf(
        widget,
        new TextView(
            widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight(), text));
  }

  public static AbstractWidget text(Component text, int x, int y, int width, int height) {
    return new TextView(x, y, width, height, text);
  }

  public static AbstractWidget text(Component text, int x, int y, float scale) {
    Font font = Minecraft.getInstance().font;
    return new TextView(
        x,
        y,
        ScaledText.getScaledWidth(font, text, scale),
        ScaledText.getScaledHeight(font, scale),
        text);
  }

  public static AbstractWidget centeredText(Component text, int centerX, int y, float scale) {
    int width = ScaledText.getScaledWidth(Minecraft.getInstance().font, text, scale);
    return text(text, centerX - width / 2, y, scale);
  }

  private static AbstractWidget withStateOf(Widget widget, AbstractWidget view) {
    view.active = widget.isActive();
    view.visible = widget.isVisible();
    if (widget.getTooltipText() != null) {
      view.setTooltip(Tooltip.create(Component.literal(widget.getTooltipText())));
    }
    return view;
  }

  private static final class TextView extends AbstractWidget {

    private TextView(int x, int y, int width, int height, Component text) {
      super(x, y, width, height, text);
    }

    @Override
    protected void renderWidget(
        GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narration) {}
  }
}
