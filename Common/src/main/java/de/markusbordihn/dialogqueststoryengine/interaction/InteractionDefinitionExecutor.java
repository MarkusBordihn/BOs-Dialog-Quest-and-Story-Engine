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

package de.markusbordihn.dialogqueststoryengine.interaction;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class InteractionDefinitionExecutor {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final String ONCE_FACT_PREFIX = "dqse.interaction_once.";

  private InteractionDefinitionExecutor() {}

  public static void execute(
      InteractionDefinition definition, ServerPlayer player, MinecraftServer server) {
    PlayerState playerState = PlayerStateService.get(player.getUUID()).orElse(null);
    if (playerState == null) {
      log.warn(
          "{} Interaction definition {} skipped for {} - player state not loaded",
          Constants.LOG_PREFIX,
          definition.id(),
          player.getName().getString());
      if (player.hasPermissions(2)) {
        player.sendSystemMessage(
            Component.literal("⚠ " + definition.id() + ": player state not loaded")
                .withStyle(ChatFormatting.YELLOW));
      }
      return;
    }

    execute(definition, player, server, playerState);
  }

  public static void execute(
      InteractionDefinition definition,
      ServerPlayer player,
      MinecraftServer server,
      PlayerState playerState) {
    String onceFactKey = onceFactKey(definition.id());
    if (definition.once() && playerState.hasFact(FactScope.PLAYER, onceFactKey)) {
      return;
    }

    if (!definition.conditions().evaluate(new ConditionContext(player, playerState, server))) {
      log.debug(
          "{} Interaction definition {} conditions not met", Constants.LOG_PREFIX, definition.id());
      return;
    }

    definition
        .actions()
        .execute(
            new ActionContext(
                player, playerState, server, "interaction-" + definition.id(), Optional.empty()));

    if (definition.once()) {
      playerState.setFact(FactScope.PLAYER, onceFactKey, FactValue.of(true));
    }
  }

  public static String onceFactKey(ResourceLocation definitionId) {
    return ONCE_FACT_PREFIX + definitionId.getNamespace() + "." + definitionId.getPath();
  }
}
