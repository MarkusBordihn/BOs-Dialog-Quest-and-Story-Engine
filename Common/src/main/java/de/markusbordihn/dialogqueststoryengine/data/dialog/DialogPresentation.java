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

package de.markusbordihn.dialogqueststoryengine.data.dialog;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record DialogPresentation(
    Optional<DialogThemeReference> theme,
    Optional<ResourceLocation> background,
    Optional<ResourceLocation> portrait,
    Optional<ResourceLocation> scene,
    Optional<DialogMood> mood,
    Optional<DialogSizing> sizing,
    Optional<Integer> height,
    Optional<Boolean> closeButton) {

  public static final DialogPresentation EMPTY =
      new DialogPresentation(
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty(),
          Optional.empty());

  public static DialogPresentation themed(DialogThemeReference theme) {
    return new DialogPresentation(
        Optional.of(theme),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty());
  }

  public static DialogPresentation read(FriendlyByteBuf buffer) {
    return new DialogPresentation(
        buffer.readOptional(DialogThemeReference::read),
        buffer.readOptional(FriendlyByteBuf::readResourceLocation),
        buffer.readOptional(FriendlyByteBuf::readResourceLocation),
        buffer.readOptional(FriendlyByteBuf::readResourceLocation),
        buffer.readOptional(moodBuffer -> moodBuffer.readEnum(DialogMood.class)),
        buffer.readOptional(sizingBuffer -> sizingBuffer.readEnum(DialogSizing.class)),
        buffer.readOptional(FriendlyByteBuf::readVarInt),
        buffer.readOptional(FriendlyByteBuf::readBoolean));
  }

  public void write(FriendlyByteBuf buffer) {
    buffer.writeOptional(this.theme, (themeBuffer, reference) -> reference.write(themeBuffer));
    buffer.writeOptional(this.background, FriendlyByteBuf::writeResourceLocation);
    buffer.writeOptional(this.portrait, FriendlyByteBuf::writeResourceLocation);
    buffer.writeOptional(this.scene, FriendlyByteBuf::writeResourceLocation);
    buffer.writeOptional(this.mood, FriendlyByteBuf::writeEnum);
    buffer.writeOptional(this.sizing, FriendlyByteBuf::writeEnum);
    buffer.writeOptional(this.height, FriendlyByteBuf::writeVarInt);
    buffer.writeOptional(this.closeButton, FriendlyByteBuf::writeBoolean);
  }

  public DialogPresentation withDefaults(DialogPresentation defaults) {
    return new DialogPresentation(
        this.theme.or(defaults::theme),
        this.background.or(defaults::background),
        this.portrait.or(defaults::portrait),
        this.scene.or(defaults::scene),
        this.mood.or(defaults::mood),
        this.sizing.or(defaults::sizing),
        this.height.or(defaults::height),
        this.closeButton.or(defaults::closeButton));
  }

  public DialogPresentation withDefaultSizing(DialogSizing defaultSizing) {
    return new DialogPresentation(
        this.theme,
        this.background,
        this.portrait,
        this.scene,
        this.mood,
        this.sizing.or(() -> Optional.of(defaultSizing)),
        this.height,
        this.closeButton);
  }
}
