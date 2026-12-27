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

package de.markusbordihn.dialogqueststoryengine.session;

import de.markusbordihn.dialogqueststoryengine.content.ChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.debug.ConditionResult;
import de.markusbordihn.dialogqueststoryengine.data.debug.ExecutionTraceEntry;
import de.markusbordihn.dialogqueststoryengine.data.debug.TraceEventType;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.debug.ExecutionTraceService;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.SessionRejectedPacket;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

final class SessionSupport {

  private SessionSupport() {}

  static PlayerState getOrCreatePlayerState(ServerPlayer player) {
    return PlayerStateService.get(player.getUUID())
        .orElseGet(() -> new PlayerState(player.getUUID()));
  }

  static ActionContext actionContext(
      ServerPlayer player, PlayerState playerState, Session session) {
    return new ActionContext(
        player,
        playerState,
        player.server,
        "session-" + session.sessionId(),
        Optional.of(new SessionContext(session.sessionId(), session.sessionType())));
  }

  static void reject(ServerPlayer player, UUID sessionId, SessionRejectionReason reason) {
    NetworkHandlerManager.sendToPlayer(player, new SessionRejectedPacket(sessionId, reason));
  }

  static void warnOperator(ServerPlayer player, String reason) {
    if (player.hasPermissions(2)) {
      player.sendSystemMessage(
          Component.literal("⚠ " + reason).withStyle(ChatFormatting.YELLOW));
    }
  }

  static void recordTrace(
      ServerPlayer player,
      Session session,
      ResourceLocation contentId,
      TraceEventType eventType,
      Optional<String> choiceId) {
    ExecutionTraceService.record(
        player.getUUID(),
        new ExecutionTraceEntry(
            System.currentTimeMillis(),
            session.sessionId(),
            contentId,
            eventType,
            ConditionResult.NONE,
            List.of(),
            choiceId,
            Optional.empty()));
  }

  static void recordTrace(
      ServerPlayer player,
      UUID sessionId,
      ResourceLocation contentId,
      TraceEventType eventType,
      ConditionResult conditionResult,
      String detail) {
    ExecutionTraceService.record(
        player.getUUID(),
        new ExecutionTraceEntry(
            System.currentTimeMillis(),
            sessionId,
            contentId,
            eventType,
            conditionResult,
            List.of(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(detail)));
  }

  static List<String> filterAllowedChoiceIds(
      List<? extends ChoiceDefinition> choices, ConditionContext conditionContext) {
    List<String> allowed = new ArrayList<>();
    for (ChoiceDefinition choice : choices) {
      if (choice.conditions().evaluate(conditionContext)) {
        allowed.add(choice.id());
      }
    }

    return allowed;
  }

  static Map<String, String> buildChoiceLabels(
      List<? extends ChoiceDefinition> choices, List<String> allowedChoiceIds) {
    Map<String, String> labels = new HashMap<>(allowedChoiceIds.size());
    for (ChoiceDefinition choice : choices) {
      if (allowedChoiceIds.contains(choice.id())) {
        labels.put(choice.id(), choice.labelKey());
      }
    }
    return labels;
  }
}
