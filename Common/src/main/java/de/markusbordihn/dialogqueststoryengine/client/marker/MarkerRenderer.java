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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.markusbordihn.dialogqueststoryengine.client.ClientProgressState;
import de.markusbordihn.dialogqueststoryengine.config.ClientMarkersConfig;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class MarkerRenderer {

  private static final float BOB_AMPLITUDE = 0.05f;
  private static final float BOB_SPEED = 0.1f;
  private static final float SPIN_DEGREES_PER_TICK = 2.0f;
  private static final float STATUS_TEXT_SCALE = 0.025f;
  private static final double STATUS_TEXT_OFFSET_Y = 0.25;
  private static final int STATUS_TEXT_DEFAULT_COLOR = 0xFFFFFFFF;
  private static final int STATUS_TEXT_BACKGROUND_COLOR = 0x80000000;
  private static final double VISIBLE_EXTENT = 4.0;

  private MarkerRenderer() {}

  public static void renderMarkers(
      PoseStack poseStack, Camera camera, Frustum frustum, float partialTick) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.player == null
        || minecraft.level == null
        || !ClientMarkersConfig.isMarkersEnabled()) {
      return;
    }

    List<ClientMarker> markers = MarkerClientData.getMarkers();
    if (markers.isEmpty()) {
      return;
    }

    ResourceLocation currentDimension = minecraft.level.dimension().location();
    MarkerEntityLookup.resolveOncePerTick(minecraft.level, markers);

    Vec3 cameraPosition = camera.getPosition();
    double maxDistanceSquared =
        (double) ClientMarkersConfig.getRenderDistance() * ClientMarkersConfig.getRenderDistance();

    List<MarkerRenderJob> renderJobs = new ArrayList<>();
    for (ClientMarker marker : markers) {
      for (Vec3 anchor : resolveAnchors(marker, currentDimension)) {
        double distanceSquared = anchor.distanceToSqr(cameraPosition);
        if (distanceSquared <= maxDistanceSquared && isInView(frustum, marker, anchor)) {
          renderJobs.add(new MarkerRenderJob(marker, anchor, distanceSquared));
        }
      }
    }

    if (renderJobs.isEmpty()) {
      return;
    }

    renderJobs.sort(Comparator.comparingDouble(MarkerRenderJob::distanceSquared));
    int renderedCount = Math.min(renderJobs.size(), ClientMarkersConfig.getMaxRendered());

    MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
    float animationTime = minecraft.level.getGameTime() + partialTick;

    for (int i = 0; i < renderedCount; i++) {
      MarkerRenderJob renderJob = renderJobs.get(i);
      renderMarkerItem(
          minecraft, poseStack, bufferSource, camera, renderJob, animationTime, cameraPosition);
      renderStatusText(
          minecraft, poseStack, bufferSource, camera, renderJob, cameraPosition);
    }

    bufferSource.endBatch();
  }

  private static boolean isInView(Frustum frustum, ClientMarker marker, Vec3 anchor) {
    if (frustum == null) {
      return true;
    }

    double extent = VISIBLE_EXTENT * Math.max(1.0, marker.appearance().scale());
    return frustum.isVisible(new AABB(anchor, anchor).inflate(extent));
  }

  private static List<Vec3> resolveAnchors(
      ClientMarker marker, ResourceLocation currentDimension) {
    MarkerAppearance appearance = marker.appearance();
    if (!(marker.target() instanceof MarkerTarget.BlockTarget blockTarget)) {
      List<Vec3> anchors = new ArrayList<>();
      for (Entity entity : MarkerEntityLookup.entitiesOf(marker.target())) {
        if (!entity.isRemoved()) {
          anchors.add(entityAnchor(entity, appearance));
        }
      }
      return anchors;
    }

    if (!blockTarget.dimension().equals(currentDimension)) {
      return List.of();
    }

    BlockPos blockPos = blockTarget.blockPos();
    return List.of(
        new Vec3(
            blockPos.getX() + 0.5 + appearance.offsetX(),
            blockPos.getY() + 1.0 + appearance.offsetY(),
            blockPos.getZ() + 0.5 + appearance.offsetZ()));
  }

  private static Vec3 entityAnchor(Entity entity, MarkerAppearance appearance) {
    return new Vec3(
        entity.getX() + appearance.offsetX(),
        entity.getBoundingBox().maxY + appearance.offsetY(),
        entity.getZ() + appearance.offsetZ());
  }

  private static void renderMarkerItem(
      Minecraft minecraft,
      PoseStack poseStack,
      MultiBufferSource.BufferSource bufferSource,
      Camera camera,
      MarkerRenderJob renderJob,
      float animationTime,
      Vec3 cameraPosition) {
    ClientMarker marker = renderJob.marker();
    Item item = BuiltInRegistries.ITEM.get(marker.itemId());
    if (item == Items.AIR) {
      return;
    }

    MarkerAppearance appearance = marker.appearance();
    float alpha =
        appearance.hasCustomAlpha() ? appearance.alpha() : ClientMarkersConfig.getDefaultAlpha();
    int tintColor =
        appearance.hasCustomTint() ? appearance.tintColor() : ClientMarkersConfig.getDefaultTint();

    poseStack.pushPose();
    Vec3 anchor = renderJob.anchor();
    double bobOffset =
        appearance.bob() ? Mth.sin(animationTime * BOB_SPEED) * BOB_AMPLITUDE : 0.0;
    poseStack.translate(
        anchor.x - cameraPosition.x,
        anchor.y - cameraPosition.y + bobOffset,
        anchor.z - cameraPosition.z);
    if (appearance.billboard()) {
      poseStack.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
      poseStack.mulPose(Axis.XP.rotationDegrees(camera.getXRot()));
    }
    if (appearance.spin()) {
      poseStack.mulPose(Axis.YP.rotationDegrees(animationTime * SPIN_DEGREES_PER_TICK));
    }
    poseStack.scale(appearance.scale(), appearance.scale(), appearance.scale());

    HologramBufferSource hologramBufferSource =
        new HologramBufferSource(bufferSource, tintColor, alpha);
    minecraft
        .getItemRenderer()
        .renderStatic(
            new ItemStack(item),
            ItemDisplayContext.FIXED,
            LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,
            poseStack,
            hologramBufferSource,
            minecraft.level,
            0);
    poseStack.popPose();
  }

  private static void renderStatusText(
      Minecraft minecraft,
      PoseStack poseStack,
      MultiBufferSource.BufferSource bufferSource,
      Camera camera,
      MarkerRenderJob renderJob,
      Vec3 cameraPosition) {
    ClientMarker marker = renderJob.marker();
    if (marker.statusText().isEmpty()) {
      return;
    }

    Component statusComponent = resolveStatusText(marker.statusText().get());
    if (statusComponent.getString().isEmpty()) {
      return;
    }

    MarkerStatusText statusText = marker.statusText().get();
    int textColor =
        statusText.color() != MarkerStatusText.CLIENT_DEFAULT_COLOR
            ? statusText.color()
            : STATUS_TEXT_DEFAULT_COLOR;

    Vec3 anchor = renderJob.anchor();
    double textY =
        anchor.y - marker.appearance().offsetY() + STATUS_TEXT_OFFSET_Y - cameraPosition.y;

    poseStack.pushPose();
    poseStack.translate(anchor.x - cameraPosition.x, textY, anchor.z - cameraPosition.z);
    poseStack.mulPose(Axis.YP.rotationDegrees(-camera.getYRot()));
    poseStack.mulPose(Axis.XP.rotationDegrees(camera.getXRot()));
    poseStack.scale(-STATUS_TEXT_SCALE, -STATUS_TEXT_SCALE, STATUS_TEXT_SCALE);

    Font font = minecraft.font;
    font.drawInBatch(
        statusComponent,
        -font.width(statusComponent) / 2.0f,
        0,
        textColor,
        false,
        poseStack.last().pose(),
        bufferSource,
        Font.DisplayMode.SEE_THROUGH,
        STATUS_TEXT_BACKGROUND_COLOR,
        LightTexture.FULL_BRIGHT);
    poseStack.popPose();
  }

  private static Component resolveStatusText(MarkerStatusText statusText) {
    String resolved = statusText.literal() ? statusText.value() : I18n.get(statusText.value());

    if (statusText.questId().isPresent() && statusText.stepId().isPresent()) {
      StepProgress stepProgress =
          stepProgressFor(statusText.questId().get(), statusText.stepId().get());
      if (stepProgress == null) {
        return Component.empty();
      }
      resolved =
          resolved
              .replace(
                  MarkerStatusText.PLACEHOLDER_CURRENT, String.valueOf(stepProgress.progress()))
              .replace(
                  MarkerStatusText.PLACEHOLDER_REQUIRED, String.valueOf(stepProgress.required()));
    }

    return Component.literal(resolved);
  }

  private static StepProgress stepProgressFor(ResourceLocation questId, String stepId) {
    return ClientProgressState.quest(questId)
        .map(questProgress -> questProgress.steps().get(stepId))
        .orElse(null);
  }

  private record MarkerRenderJob(ClientMarker marker, Vec3 anchor, double distanceSquared) {}
}
