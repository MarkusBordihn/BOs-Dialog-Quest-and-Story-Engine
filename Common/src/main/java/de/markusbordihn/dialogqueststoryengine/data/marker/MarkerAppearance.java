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

package de.markusbordihn.dialogqueststoryengine.data.marker;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record MarkerAppearance(
    float offsetX,
    float offsetY,
    float offsetZ,
    float scale,
    float alpha,
    int tintColor,
    boolean billboard,
    boolean spin,
    boolean bob) {

  public static final float CLIENT_DEFAULT_ALPHA = -1.0f;
  public static final int CLIENT_DEFAULT_TINT = 0;

  public static final MarkerAppearance DEFAULT =
      new MarkerAppearance(
          0.0f, 0.75f, 0.0f, 0.5f, CLIENT_DEFAULT_ALPHA, CLIENT_DEFAULT_TINT, true, false, true);

  private static final String TAG_OFFSET_X = "OffsetX";
  private static final String TAG_OFFSET_Y = "OffsetY";
  private static final String TAG_OFFSET_Z = "OffsetZ";
  private static final String TAG_SCALE = "Scale";
  private static final String TAG_ALPHA = "Alpha";
  private static final String TAG_TINT_COLOR = "TintColor";
  private static final String TAG_BILLBOARD = "Billboard";
  private static final String TAG_SPIN = "Spin";
  private static final String TAG_BOB = "Bob";

  public boolean hasCustomAlpha() {
    return this.alpha >= 0.0f;
  }

  public boolean hasCustomTint() {
    return this.tintColor != CLIENT_DEFAULT_TINT;
  }

  public void writeToBuffer(FriendlyByteBuf buffer) {
    buffer.writeFloat(this.offsetX);
    buffer.writeFloat(this.offsetY);
    buffer.writeFloat(this.offsetZ);
    buffer.writeFloat(this.scale);
    buffer.writeFloat(this.alpha);
    buffer.writeInt(this.tintColor);
    buffer.writeBoolean(this.billboard);
    buffer.writeBoolean(this.spin);
    buffer.writeBoolean(this.bob);
  }

  public static MarkerAppearance readFromBuffer(FriendlyByteBuf buffer) {
    return new MarkerAppearance(
        buffer.readFloat(),
        buffer.readFloat(),
        buffer.readFloat(),
        buffer.readFloat(),
        buffer.readFloat(),
        buffer.readInt(),
        buffer.readBoolean(),
        buffer.readBoolean(),
        buffer.readBoolean());
  }

  public CompoundTag save() {
    CompoundTag tag = new CompoundTag();
    tag.putFloat(TAG_OFFSET_X, this.offsetX);
    tag.putFloat(TAG_OFFSET_Y, this.offsetY);
    tag.putFloat(TAG_OFFSET_Z, this.offsetZ);
    tag.putFloat(TAG_SCALE, this.scale);
    tag.putFloat(TAG_ALPHA, this.alpha);
    tag.putInt(TAG_TINT_COLOR, this.tintColor);
    tag.putBoolean(TAG_BILLBOARD, this.billboard);
    tag.putBoolean(TAG_SPIN, this.spin);
    tag.putBoolean(TAG_BOB, this.bob);
    return tag;
  }

  public static MarkerAppearance load(CompoundTag tag) {
    if (tag.isEmpty()) {
      return DEFAULT;
    }

    return new MarkerAppearance(
        tag.getFloat(TAG_OFFSET_X),
        tag.getFloat(TAG_OFFSET_Y),
        tag.getFloat(TAG_OFFSET_Z),
        tag.getFloat(TAG_SCALE),
        tag.getFloat(TAG_ALPHA),
        tag.getInt(TAG_TINT_COLOR),
        tag.getBoolean(TAG_BILLBOARD),
        tag.getBoolean(TAG_SPIN),
        tag.getBoolean(TAG_BOB));
  }
}
