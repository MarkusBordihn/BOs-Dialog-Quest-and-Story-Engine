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

package de.markusbordihn.dialogqueststoryengine.server.commands;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.MarkerSavedData;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class MarkerCommand extends Command {

  private static final double TARGET_RANGE = 12.0;
  private static final String ARGUMENT_ITEM = "item";
  private static final String ARGUMENT_SCALE = "scale";
  private static final String ARGUMENT_ALPHA = "alpha";
  private static final String ARGUMENT_TINT = "tint";
  private static final String COMMAND_MARKER_NAMESPACE = "dqse_marker";

  private MarkerCommand() {}

  public static ArgumentBuilder<CommandSourceStack, ?> register() {
    return Commands.literal("marker")
        .requires(source -> source.hasPermission(PERMISSION_LEVEL))
        .then(
            Commands.literal("set")
                .then(
                    Commands.argument(ARGUMENT_ITEM, ResourceLocationArgument.id())
                        .executes(
                            context ->
                                executeSet(
                                    context.getSource(),
                                    ResourceLocationArgument.getId(context, ARGUMENT_ITEM),
                                    MarkerAppearance.DEFAULT.scale(),
                                    MarkerAppearance.CLIENT_DEFAULT_ALPHA,
                                    null))
                        .then(
                            Commands.argument(
                                    ARGUMENT_SCALE, FloatArgumentType.floatArg(0.1f, 5.0f))
                                .executes(
                                    context ->
                                        executeSet(
                                            context.getSource(),
                                            ResourceLocationArgument.getId(context, ARGUMENT_ITEM),
                                            FloatArgumentType.getFloat(context, ARGUMENT_SCALE),
                                            MarkerAppearance.CLIENT_DEFAULT_ALPHA,
                                            null))
                                .then(
                                    Commands.argument(
                                            ARGUMENT_ALPHA,
                                            FloatArgumentType.floatArg(0.0f, 1.0f))
                                        .executes(
                                            context ->
                                                executeSet(
                                                    context.getSource(),
                                                    ResourceLocationArgument.getId(
                                                        context, ARGUMENT_ITEM),
                                                    FloatArgumentType.getFloat(
                                                        context, ARGUMENT_SCALE),
                                                    FloatArgumentType.getFloat(
                                                        context, ARGUMENT_ALPHA),
                                                    null))
                                        .then(
                                            Commands.argument(
                                                    ARGUMENT_TINT, StringArgumentType.string())
                                                .executes(
                                                    context ->
                                                        executeSet(
                                                            context.getSource(),
                                                            ResourceLocationArgument.getId(
                                                                context, ARGUMENT_ITEM),
                                                            FloatArgumentType.getFloat(
                                                                context, ARGUMENT_SCALE),
                                                            FloatArgumentType.getFloat(
                                                                context, ARGUMENT_ALPHA),
                                                            StringArgumentType.getString(
                                                                context, ARGUMENT_TINT))))))))
        .then(Commands.literal("clear").executes(context -> executeClear(context.getSource())))
        .then(Commands.literal("list").executes(context -> executeList(context.getSource())));
  }

  private static int executeSet(
      CommandSourceStack source,
      ResourceLocation itemId,
      float scale,
      float alpha,
      String tintValue)
      throws CommandSyntaxException {
    ServerPlayer player = source.getPlayerOrException();
    if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
      sendFailureMessage(source, "Unknown item: " + itemId);
      return 0;
    }

    int tintColor = MarkerAppearance.CLIENT_DEFAULT_TINT;
    if (tintValue != null) {
      if (!tintValue.matches("#[0-9a-fA-F]{6}")) {
        sendFailureMessage(source, "Invalid tint color, expected #RRGGBB: " + tintValue);
        return 0;
      }
      tintColor = 0xFF000000 | Integer.parseInt(tintValue.substring(1), 16);
    }

    MarkerTarget target = resolveLookTarget(player);
    if (target == null) {
      sendFailureMessage(source, "No entity or block in view to place a marker on.");
      return 0;
    }

    MarkerAppearance appearance =
        new MarkerAppearance(
            MarkerAppearance.DEFAULT.offsetX(),
            MarkerAppearance.DEFAULT.offsetY(),
            MarkerAppearance.DEFAULT.offsetZ(),
            scale,
            alpha,
            tintColor,
            MarkerAppearance.DEFAULT.billboard(),
            MarkerAppearance.DEFAULT.spin(),
            MarkerAppearance.DEFAULT.bob());
    MarkerDefinition definition =
        new MarkerDefinition(
            markerIdFor(target),
            1,
            itemId,
            target,
            appearance,
            Optional.empty(),
            ConditionGroup.ALWAYS_TRUE,
            MarkerSource.COMMAND);

    MarkerSavedData.get(source.getServer()).register(definition);
    sendSuccessMessage(
        source, "✔ Placed marker '" + definition.id() + "' with item " + itemId + ".");
    return 1;
  }

  private static int executeClear(CommandSourceStack source) throws CommandSyntaxException {
    ServerPlayer player = source.getPlayerOrException();
    MarkerTarget target = resolveLookTarget(player);
    if (target == null) {
      sendFailureMessage(source, "No entity or block in view to clear markers from.");
      return 0;
    }

    int removed = MarkerSavedData.get(source.getServer()).removeByTarget(target);
    if (removed == 0) {
      sendFailureMessage(source, "No command markers found on the targeted entity or block.");
      return 0;
    }

    sendSuccessMessage(source, "✖ Removed " + removed + " marker(s).");
    return 1;
  }

  private static int executeList(CommandSourceStack source) {
    MarkerSavedData data = MarkerSavedData.get(source.getServer());
    if (data.size() == 0) {
      sendInfoMessage(source, "No command markers registered.");
      return 0;
    }

    sendInfoMessage(source, "Command markers (" + data.size() + "):");
    for (MarkerDefinition definition : data.all()) {
      sendInfoMessage(
          source,
          "- " + definition.id() + " → " + definition.itemId() + " on " + definition.target());
    }
    return 1;
  }

  private static MarkerTarget resolveLookTarget(ServerPlayer player) {
    Vec3 eyePosition = player.getEyePosition();
    Vec3 viewVector = player.getViewVector(1.0f);
    Vec3 endPosition = eyePosition.add(viewVector.scale(TARGET_RANGE));
    EntityHitResult entityHitResult =
        ProjectileUtil.getEntityHitResult(
            player.level(),
            player,
            eyePosition,
            endPosition,
            new AABB(eyePosition, endPosition).inflate(1.0),
            entity -> entity != player && entity.isPickable());
    if (entityHitResult != null) {
      return new MarkerTarget.EntityTarget(entityHitResult.getEntity().getUUID());
    }

    HitResult hitResult = player.pick(TARGET_RANGE, 1.0f, false);
    if (hitResult instanceof BlockHitResult blockHitResult
        && hitResult.getType() == HitResult.Type.BLOCK) {
      return new MarkerTarget.BlockTarget(
          player.level().dimension().location(), blockHitResult.getBlockPos());
    }

    return null;
  }

  private static ResourceLocation markerIdFor(MarkerTarget target) {
    if (target instanceof MarkerTarget.EntityTarget entityTarget) {
      return new ResourceLocation(COMMAND_MARKER_NAMESPACE, "entity/" + entityTarget.entityId());
    }

    MarkerTarget.BlockTarget blockTarget = (MarkerTarget.BlockTarget) target;
    return new ResourceLocation(
        COMMAND_MARKER_NAMESPACE,
        "block/"
            + blockTarget.dimension().getNamespace()
            + "/"
            + blockTarget.dimension().getPath()
            + "/"
            + blockTarget.blockPos().getX()
            + "_"
            + blockTarget.blockPos().getY()
            + "_"
            + blockTarget.blockPos().getZ());
  }
}
