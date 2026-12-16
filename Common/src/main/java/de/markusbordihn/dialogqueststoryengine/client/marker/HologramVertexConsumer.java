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

package de.markusbordihn.dialogqueststoryengine.client.marker;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Both the element-chain {@code color(...)} path and the bulk {@code vertex(...)} path must be
 * intercepted, because {@code BufferBuilder} writes bulk vertex data (used by item quad rendering)
 * directly without calling {@code color(...)}.
 */
public class HologramVertexConsumer implements VertexConsumer {

  private final VertexConsumer delegate;
  private final float tintRed;
  private final float tintGreen;
  private final float tintBlue;
  private final float forcedAlpha;

  public HologramVertexConsumer(
      VertexConsumer delegate, float tintRed, float tintGreen, float tintBlue, float forcedAlpha) {
    this.delegate = delegate;
    this.tintRed = tintRed;
    this.tintGreen = tintGreen;
    this.tintBlue = tintBlue;
    this.forcedAlpha = forcedAlpha;
  }

  @Override
  public VertexConsumer vertex(double x, double y, double z) {
    this.delegate.vertex(x, y, z);
    return this;
  }

  @Override
  public VertexConsumer color(int red, int green, int blue, int alpha) {
    this.delegate.color(
        (int) (red * this.tintRed),
        (int) (green * this.tintGreen),
        (int) (blue * this.tintBlue),
        (int) (alpha * this.forcedAlpha));
    return this;
  }

  @Override
  public void vertex(
      float x,
      float y,
      float z,
      float red,
      float green,
      float blue,
      float alpha,
      float u,
      float v,
      int overlay,
      int light,
      float normalX,
      float normalY,
      float normalZ) {
    this.delegate.vertex(
        x,
        y,
        z,
        red * this.tintRed,
        green * this.tintGreen,
        blue * this.tintBlue,
        alpha * this.forcedAlpha,
        u,
        v,
        overlay,
        light,
        normalX,
        normalY,
        normalZ);
  }

  @Override
  public VertexConsumer uv(float u, float v) {
    this.delegate.uv(u, v);
    return this;
  }

  @Override
  public VertexConsumer overlayCoords(int u, int v) {
    this.delegate.overlayCoords(u, v);
    return this;
  }

  @Override
  public VertexConsumer uv2(int u, int v) {
    this.delegate.uv2(u, v);
    return this;
  }

  @Override
  public VertexConsumer normal(float x, float y, float z) {
    this.delegate.normal(x, y, z);
    return this;
  }

  @Override
  public void endVertex() {
    this.delegate.endVertex();
  }

  @Override
  public void defaultColor(int red, int green, int blue, int alpha) {
    this.delegate.defaultColor(
        (int) (red * this.tintRed),
        (int) (green * this.tintGreen),
        (int) (blue * this.tintBlue),
        (int) (alpha * this.forcedAlpha));
  }

  @Override
  public void unsetDefaultColor() {
    this.delegate.unsetDefaultColor();
  }
}
