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

package de.markusbordihn.dialogqueststoryengine.client.story;

import de.markusbordihn.dialogqueststoryengine.client.screen.theme.ChoiceListLayout;
import de.markusbordihn.dialogqueststoryengine.client.screen.theme.ScrollableChoiceList;
import de.markusbordihn.dialogqueststoryengine.client.screen.theme.ThemedScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.theme.VerticalScrollbar;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.SubmitChoicePacket;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public abstract class StoryScreen extends ThemedScreen {

  protected static final int LINE_SPACING = 2;

  protected ScrollableChoiceList choiceList = ScrollableChoiceList.EMPTY;
  private Optional<VerticalScrollbar> draggedScrollbar = Optional.empty();

  protected StoryScreen(Component title, Theme theme) {
    super(title, theme);
  }

  protected static void scheduleOpen(Screen screen) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft == null) {
      return;
    }

    minecraft.execute(() -> minecraft.setScreen(screen));
  }

  protected void renderRevealedText(
      GuiGraphics graphics, ThemeArea textArea, TypewriterAnimator animator, int textColor) {
    int lineHeight = this.lineHeight();

    enableLogicalScissor(graphics, textArea);

    List<String> revealedLines = animator.getRevealedLines();
    for (int i = 0; i < revealedLines.size(); i++) {
      graphics.drawString(
          this.font,
          revealedLines.get(i),
          textArea.x(),
          textArea.y() + i * lineHeight,
          textColor,
          false);
    }

    String partialLine = animator.getPartialLine();
    if (!partialLine.isEmpty()) {
      graphics.drawString(
          this.font,
          partialLine,
          textArea.x(),
          textArea.y() + revealedLines.size() * lineHeight,
          textColor,
          false);
    }

    graphics.disableScissor();
  }

  @Override
  public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
    if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
      this.onClose();
      return true;
    }

    if (keyCode == GLFW.GLFW_KEY_SPACE) {
      this.onSpacePressed();
      return true;
    }

    return switch (keyCode) {
      case GLFW.GLFW_KEY_PAGE_UP -> this.choiceList.scroll(-1);
      case GLFW.GLFW_KEY_PAGE_DOWN -> this.choiceList.scroll(1);
      default -> super.keyPressed(keyCode, scanCode, modifiers);
    };
  }

  @Override
  public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
    return delta != 0 && this.choiceList.scroll(delta > 0 ? -1 : 1);
  }

  @Override
  public boolean mouseClicked(double mouseX, double mouseY, int button) {
    if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
      return super.mouseClicked(mouseX, mouseY, button);
    }

    double logicalX = this.viewport.toLogicalX(mouseX);
    double logicalY = this.viewport.toLogicalY(mouseY);
    this.draggedScrollbar =
        this.scrollbars().stream()
            .filter(scrollbar -> scrollbar.contains(logicalX, logicalY))
            .findFirst();
    this.draggedScrollbar.ifPresent(scrollbar -> scrollbar.moveThumbTo(logicalY));
    return this.draggedScrollbar.isPresent() || super.mouseClicked(mouseX, mouseY, button);
  }

  @Override
  public boolean mouseDragged(
      double mouseX, double mouseY, int button, double dragX, double dragY) {
    this.draggedScrollbar.ifPresent(
        scrollbar -> scrollbar.moveThumbTo(this.viewport.toLogicalY(mouseY)));
    return this.draggedScrollbar.isPresent()
        || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
  }

  @Override
  public boolean mouseReleased(double mouseX, double mouseY, int button) {
    this.draggedScrollbar = Optional.empty();
    return super.mouseReleased(mouseX, mouseY, button);
  }

  protected List<VerticalScrollbar> scrollbars() {
    return this.choiceList.scrollbar().stream().toList();
  }

  protected void renderScrollbars(GuiGraphics graphics, int thumbColor) {
    this.scrollbars().forEach(scrollbar -> scrollbar.render(graphics, thumbColor));
  }

  protected void showChoices(ThemeArea area, List<Button> buttons) {
    this.choiceList.buttons().forEach(this::removeWidget);
    this.choiceList = new ScrollableChoiceList(area, buttons);
    buttons.forEach(this::addRenderableWidget);
  }

  protected static Button createButton(Component label, Runnable onPressed) {
    return Button.builder(label, pressed -> onPressed.run())
        .size(0, ChoiceListLayout.BUTTON_HEIGHT)
        .build();
  }

  protected void submitChoice(UUID sessionId, String choiceId, int revision) {
    this.choiceList.buttons().forEach(button -> button.active = false);
    NetworkHandlerManager.sendToServer(new SubmitChoicePacket(sessionId, choiceId, revision));
  }

  protected int lineHeight() {
    return this.font.lineHeight + LINE_SPACING;
  }

  protected int visibleLines(ThemeArea textArea) {
    return Math.max(1, (textArea.height() + LINE_SPACING) / this.lineHeight());
  }

  protected void onSpacePressed() {}
}
