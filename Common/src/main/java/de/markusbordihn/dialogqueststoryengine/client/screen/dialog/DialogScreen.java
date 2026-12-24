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

package de.markusbordihn.dialogqueststoryengine.client.screen.dialog;

import de.markusbordihn.dialogqueststoryengine.client.screen.theme.VerticalScrollbar;
import de.markusbordihn.dialogqueststoryengine.client.story.PagedText;
import de.markusbordihn.dialogqueststoryengine.client.story.StoryScreen;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDisplayEntry;
import de.markusbordihn.dialogqueststoryengine.data.theme.Theme;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeArea;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSlots;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSprite;
import de.markusbordihn.dialogqueststoryengine.data.theme.layout.DialogLayout;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.ClientCloseSessionPacket;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public class DialogScreen extends StoryScreen {

  private static final int NEXT_PAGE_ARROW_HEIGHT = 4;
  private static final int NEXT_PAGE_ARROW_SPACE = 8;
  private static final int NEXT_PAGE_ARROW_BOUNCE_TICKS = 10;

  private final PagedText text = new PagedText();
  private Optional<VerticalScrollbar> textScrollbar = Optional.empty();
  private DialogSessionData sessionData;

  private DialogLayout layout;
  private int ticks;
  private boolean textStarted;
  private boolean awaitingResponse;
  private boolean sessionActive = true;

  private DialogScreen(DialogSessionData sessionData, Theme theme) {
    super(Component.empty(), theme);
    this.sessionData = sessionData;
  }

  public static void open(DialogSessionData sessionData) {
    open(sessionData, DialogThemeSelector.select(sessionData.presentation()));
  }

  private static void open(DialogSessionData sessionData, Theme theme) {
    Minecraft.getInstance().setScreen(new DialogScreen(sessionData, theme));
  }

  public UUID sessionId() {
    return this.sessionData.sessionId();
  }

  public ResourceLocation dialogId() {
    return this.sessionData.dialogId();
  }

  public void navigateToNode(DialogSessionData nodeData) {
    Theme nodeTheme = DialogThemeSelector.select(nodeData.presentation());
    if (!this.theme.equals(nodeTheme)) {
      open(nodeData, nodeTheme);
      return;
    }

    this.sessionData = nodeData;
    this.awaitingResponse = false;
    this.textStarted = false;
    this.arrangeContent();
  }

  public void onServerRejection() {
    this.awaitingResponse = false;
    this.arrangeContentAtSamePosition();
  }

  @Override
  protected void initThemed() {
    this.arrangeContentAtSamePosition();
  }

  @Override
  public void tick() {
    this.ticks++;
    this.text.animator().tick();
  }

  @Override
  protected void renderThemed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    renderTexture(graphics, this.sessionData.presentation().scene(), this.layout.scene());
    Optional<ThemeArea> backgroundArea = Optional.of(this.layout.backgroundArea());
    renderSprite(graphics, this.layout.background(), backgroundArea);
    renderSprite(graphics, this.layout.frame(), backgroundArea);
    renderSprite(graphics, this.layout.textPanel(), this.layout.textPanelArea());
    if (this.hasButtons()) {
      renderSprite(graphics, this.layout.choicesPanel(), this.layout.choicesPanelArea());
    }
    this.renderPortrait(graphics);
    this.renderSpeakerName(graphics);
    this.renderRevealedText(
        graphics, this.layout.text(), this.text.animator(), this.layout.textColor());
    this.renderScrollbars(graphics, this.layout.accentColor());
    this.renderNextPageArrow(graphics);
  }

  @Override
  protected List<VerticalScrollbar> scrollbars() {
    List<VerticalScrollbar> scrollbars = new ArrayList<>(super.scrollbars());
    this.textScrollbar.ifPresent(scrollbars::add);
    return scrollbars;
  }

  @Override
  public void onClose() {
    if (this.sessionActive) {
      NetworkHandlerManager.sendToServer(
          new ClientCloseSessionPacket(this.sessionData.sessionId()));
      this.sessionActive = false;
    }

    super.onClose();
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
    if (super.keyPressed(keyCode, scanCode, modifiers)) {
      return true;
    }

    return switch (keyCode) {
      case GLFW.GLFW_KEY_PAGE_DOWN -> this.text.advance();
      case GLFW.GLFW_KEY_PAGE_UP -> this.text.previousPage();
      default -> false;
    };
  }

  @Override
  protected void onSpacePressed() {
    this.advanceText();
  }

  @Override
  public boolean mouseClicked(double mouseX, double mouseY, int button) {
    if (super.mouseClicked(mouseX, mouseY, button)) {
      return true;
    }

    return button == GLFW.GLFW_MOUSE_BUTTON_LEFT
        && this.isMouseOverText(mouseX, mouseY)
        && this.advanceText();
  }

  @Override
  public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
    int lineCount = delta > 0 ? -1 : 1;
    if (delta != 0 && this.isMouseOverText(mouseX, mouseY) && this.text.scrollBy(lineCount)) {
      return true;
    }

    return super.mouseScrolled(mouseX, mouseY, delta);
  }

  private boolean isMouseOverText(double mouseX, double mouseY) {
    return this.layout
        .text()
        .contains(this.viewport.toLogicalX(mouseX), this.viewport.toLogicalY(mouseY));
  }

  private boolean advanceText() {
    if (this.text.advance()) {
      return true;
    }

    if (this.hasButtons()) {
      return false;
    }

    this.onClose();
    return true;
  }

  private boolean hasButtons() {
    return !this.choiceList.buttons().isEmpty();
  }

  private void renderNextPageArrow(GuiGraphics graphics) {
    boolean canContinue = this.text.hasNextPage() || !this.hasButtons();
    if (!this.text.isRevealed() || !canContinue) {
      return;
    }

    int width = 2 * NEXT_PAGE_ARROW_HEIGHT - 1;
    int left = this.layout.text().right() - width;
    int bounce = this.ticks / NEXT_PAGE_ARROW_BOUNCE_TICKS % 2;
    int top = this.layout.text().bottom() - NEXT_PAGE_ARROW_HEIGHT - 1 + bounce;
    for (int row = 0; row < NEXT_PAGE_ARROW_HEIGHT; row++) {
      graphics.fill(
          left + row,
          top + row,
          left + width - row,
          top + row + 1,
          this.layout.accentColor());
    }
  }

  private static void renderTexture(
      GuiGraphics graphics, Optional<ResourceLocation> texture, Optional<ThemeArea> area) {
    if (texture.isEmpty() || area.isEmpty()) {
      return;
    }

    ThemeSprite sprite =
        ThemeSprite.wholeTexture(texture.get(), area.get().width(), area.get().height());
    renderSprite(graphics, Optional.of(sprite), area);
  }

  private void arrangeContentAtSamePosition() {
    int firstRow = this.choiceList.firstRow();
    this.arrangeContent();
    this.choiceList.scroll(firstRow);
  }

  private void arrangeContent() {
    List<Button> buttons = this.createButtons();
    int widestLabel =
        buttons.stream()
            .mapToInt(button -> this.font.width(button.getMessage()))
            .max()
            .orElse(0);
    ThemeArea baseTextArea = this.resolvedLayout.area(ThemeSlots.TEXT);
    int textHeight =
        this.wrapText(baseTextArea, buttons.isEmpty()).size() * this.lineHeight() - LINE_SPACING;
    this.layout =
        new DialogLayout(
            DialogLayoutFitter.fit(
                this.theme,
                this.resolvedLayout,
                this.sessionData.presentation(),
                new DialogContentSize(textHeight, buttons.size(), widestLabel)));
    this.showChoices(this.layout.choices(), buttons);
    this.showText();
  }

  private void showText() {
    ThemeArea textArea = this.layout.text();
    int visibleLines = this.visibleLines(textArea);
    List<String> lines = this.wrapText(textArea, !this.hasButtons());
    if (lines.size() > visibleLines) {
      lines = this.wrapText(textArea, true);
    }

    if (this.textStarted) {
      this.text.rewrap(lines, visibleLines);
    } else {
      this.text.start(lines, visibleLines);
      this.textStarted = true;
    }
    this.textScrollbar =
        this.text.isScrollable()
            ? Optional.of(this.createTextScrollbar(textArea, visibleLines))
            : Optional.empty();
  }

  private VerticalScrollbar createTextScrollbar(ThemeArea textArea, int visibleLines) {
    ThemeArea areaAboveArrow =
        new ThemeArea(
            textArea.x(),
            textArea.y(),
            textArea.width(),
            Math.max(1, textArea.height() - NEXT_PAGE_ARROW_SPACE));
    return new VerticalScrollbar(
        areaAboveArrow,
        visibleLines,
        this.text.lastFirstLine(),
        this.text::firstLine,
        this.text::showLinesFrom);
  }

  private List<String> wrapText(ThemeArea textArea, boolean besideScrollbar) {
    ThemeArea wrapArea =
        besideScrollbar ? VerticalScrollbar.areaBesideScrollbar(textArea) : textArea;
    return this.font
        .getSplitter()
        .splitLines(
            Component.translatable(this.sessionData.textKey()), wrapArea.width(), Style.EMPTY)
        .stream()
        .map(FormattedText::getString)
        .toList();
  }

  private List<Button> createButtons() {
    List<DialogChoiceDisplayEntry> choices = this.sessionData.choices();
    List<Button> buttons = new ArrayList<>();
    for (DialogChoiceDisplayEntry choice : choices) {
      Button button =
          createButton(choiceLabel(choice), () -> this.onChoiceClicked(choice.choiceId()));
      button.active = !choice.locked() && !this.awaitingResponse;
      buttons.add(button);
    }

    boolean showCloseButton =
        this.sessionData
            .presentation()
            .closeButton()
            .orElseGet(() -> new DialogLayout(this.resolvedLayout).showCloseButton());
    if (this.sessionData.hasOnlyLockedChoices() || (choices.isEmpty() && showCloseButton)) {
      buttons.add(
          createButton(
              Component.translatable("gui.dialog_quest_and_story_engine.button.close"),
              this::onClose));
    }
    return buttons;
  }

  private static Component choiceLabel(DialogChoiceDisplayEntry choice) {
    Component label = Component.translatable(choice.labelKey());
    return choice
        .lockReasonKey()
        .<Component>map(
            reasonKey ->
                Component.translatable(
                    "gui.dialog_quest_and_story_engine.dialog.choice_locked",
                    label,
                    Component.translatable(reasonKey)))
        .orElse(label);
  }

  private void onChoiceClicked(String choiceId) {
    this.awaitingResponse = true;
    this.submitChoice(this.sessionData.sessionId(), choiceId, this.sessionData.revision());
  }

  private void renderPortrait(GuiGraphics graphics) {
    Optional<ResourceLocation> portrait = this.sessionData.presentation().portrait();
    if (portrait.isEmpty() || this.layout.portrait().isEmpty()) {
      return;
    }

    renderTexture(graphics, portrait, this.layout.portrait());
    renderSprite(graphics, this.layout.portraitFrame(), this.layout.portraitFrameArea());
  }

  private void renderSpeakerName(GuiGraphics graphics) {
    if (this.sessionData.speakerKey().isEmpty()) {
      return;
    }

    Component speaker = Component.translatable(this.sessionData.speakerKey());
    ThemeArea speakerArea = this.layout.speaker();
    int speakerX = alignedX(speakerArea, this.layout.speakerAlignment(), this.font.width(speaker));
    int speakerY = centeredY(speakerArea, this.font.lineHeight);
    graphics.drawString(this.font, speaker, speakerX, speakerY, this.layout.accentColor(), false);
  }
}
