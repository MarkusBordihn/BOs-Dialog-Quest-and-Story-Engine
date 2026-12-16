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
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Enchantment glint layers are dropped because they do not blend with the tint.
 */
public class HologramBufferSource implements MultiBufferSource {

  private static final Set<RenderType> GLINT_RENDER_TYPES =
      Set.of(
          RenderType.glint(),
          RenderType.glintDirect(),
          RenderType.glintTranslucent(),
          RenderType.entityGlint(),
          RenderType.entityGlintDirect(),
          RenderType.armorGlint(),
          RenderType.armorEntityGlint());
  private static final VertexConsumer DISCARDING_CONSUMER = new DiscardingVertexConsumer();

  private final MultiBufferSource delegate;
  private final float tintRed;
  private final float tintGreen;
  private final float tintBlue;
  private final float forcedAlpha;

  public HologramBufferSource(
      MultiBufferSource delegate, int tintColor, float forcedAlpha) {
    this.delegate = delegate;
    this.tintRed = ((tintColor >> 16) & 0xFF) / 255.0f;
    this.tintGreen = ((tintColor >> 8) & 0xFF) / 255.0f;
    this.tintBlue = (tintColor & 0xFF) / 255.0f;
    this.forcedAlpha = forcedAlpha;
  }

  @Override
  public VertexConsumer getBuffer(RenderType renderType) {
    if (GLINT_RENDER_TYPES.contains(renderType)) {
      return DISCARDING_CONSUMER;
    }

    return new HologramVertexConsumer(
        this.delegate.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS)),
        this.tintRed,
        this.tintGreen,
        this.tintBlue,
        this.forcedAlpha);
  }

  private static class DiscardingVertexConsumer implements VertexConsumer {

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
      return this;
    }

    @Override
    public VertexConsumer color(int red, int green, int blue, int alpha) {
      return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
      return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
      return this;
    }

    @Override
    public void endVertex() {}

    @Override
    public void defaultColor(int red, int green, int blue, int alpha) {}

    @Override
    public void unsetDefaultColor() {}
  }
}
