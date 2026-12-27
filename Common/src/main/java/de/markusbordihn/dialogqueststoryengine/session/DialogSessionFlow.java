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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.config.DialogConfig;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.debug.ConditionResult;
import de.markusbordihn.dialogqueststoryengine.data.debug.TraceEventType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeVariant;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionType;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionalCandidate;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacketType;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

final class DialogSessionFlow {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private DialogSessionFlow() {}

  static DialogSession open(
      ServerPlayer player, ResourceLocation dialogId, Optional<String> startNodeOverride) {
    Optional<DialogDefinition> optionalDefinition = DialogContentRegistry.get(dialogId);
    if (optionalDefinition.isEmpty()) {
      log.warn(
          "{} openDialogSession: no dialog found for '{}' - player {}",
          Constants.LOG_PREFIX,
          dialogId,
          player.getName().getString());
      SessionSupport.warnOperator(player, "Dialog not found: " + dialogId);
      return null;
    }

    DialogDefinition definition = optionalDefinition.get();
    String startNode = startNodeOverride.orElse(definition.startNode());
    if (!definition.nodes().containsKey(startNode)) {
      log.error(
          "{} openDialogSession: start node '{}' not found in dialog '{}' for player {}",
          Constants.LOG_PREFIX,
          startNode,
          dialogId,
          player.getName().getString());
      SessionSupport.warnOperator(
          player, "Start node '" + startNode + "' not found in dialog " + dialogId);
      return null;
    }

    PlayerState playerState = SessionSupport.getOrCreatePlayerState(player);
    ConditionContext conditionContext = new ConditionContext(player, playerState, player.server);
    UUID sessionId = UUID.randomUUID();
    Optional<DialogNodeDefinition> enteredNode =
        DialogNodeEntrance.resolve(definition, startNode, Optional.empty(), conditionContext);
    traceRejectedNode(player, sessionId, dialogId, startNode, enteredNode);
    if (enteredNode.isEmpty()) {
      return null;
    }

    SessionStore.closeExisting(player, SessionType.DIALOG, SessionCloseReason.NEW_SESSION_OPENED);

    DialogSession session =
        new DialogSession(sessionId, player.getUUID(), dialogId, enteredNode.get().id());
    SessionStore.register(session);
    SessionSupport.recordTrace(
        player, session, dialogId, TraceEventType.SESSION_OPENED, Optional.empty());
    sendNode(
        player,
        session,
        conditionContext,
        definition,
        enteredNode.get(),
        DialogSessionPacketType.OPEN_DIALOG);
    return session;
  }

  static void submitChoice(ServerPlayer player, DialogSession session, String choiceId) {
    Optional<DialogDefinition> optionalDefinition = DialogContentRegistry.get(session.dialogId());
    if (optionalDefinition.isEmpty()) {
      SessionStore.close(session, player, SessionCloseReason.RELOAD);
      return;
    }

    DialogDefinition definition = optionalDefinition.get();
    DialogNodeDefinition currentNode = definition.nodes().get(session.currentNodeId());
    if (currentNode == null) {
      SessionStore.close(session, player, SessionCloseReason.RELOAD);
      return;
    }

    Optional<DialogChoiceDefinition> optionalChoice =
        currentNode.choices().stream().filter(choice -> choice.id().equals(choiceId)).findFirst();
    if (optionalChoice.isEmpty()) {
      SessionSupport.reject(player, session.sessionId(), SessionRejectionReason.UNKNOWN_CHOICE);
      return;
    }

    DialogChoiceDefinition choice = optionalChoice.get();

    PlayerState playerState = SessionSupport.getOrCreatePlayerState(player);
    ConditionContext conditionContext = new ConditionContext(player, playerState, player.server);
    if (!choice.conditions().evaluate(conditionContext)) {
      SessionSupport.reject(player, session.sessionId(), SessionRejectionReason.CONDITION_FAILED);
      return;
    }

    if (DialogMemory.isConsumed(
        playerState, session.dialogId(), session.currentNodeId(), choice)) {
      SessionSupport.reject(player, session.sessionId(), SessionRejectionReason.UNKNOWN_CHOICE);
      return;
    }

    if (DialogMemory.recordSelection(
        playerState, session.dialogId(), session.currentNodeId(), choice)) {
      SessionSupport.recordTrace(
          player,
          session.sessionId(),
          session.dialogId(),
          TraceEventType.MEMORY_RECORDED,
          ConditionResult.NONE,
          "choice '" + session.currentNodeId() + "/" + choiceId + "' selected");
    }

    ActionContext actionContext = SessionSupport.actionContext(player, playerState, session);
    choice.actions().execute(actionContext);

    if (!SessionStore.isCurrent(session)) {
      return;
    }
    session.bumpRevision();

    if (choice.close() || choice.next().isEmpty()) {
      SessionStore.close(session, player, SessionCloseReason.PLAYER_CLOSED);
      return;
    }

    String nextNodeId = choice.next().get();
    if (!definition.nodes().containsKey(nextNodeId)) {
      log.warn(
          "{} submitDialogChoice: next node '{}' not found in dialog '{}' for session {}",
          Constants.LOG_PREFIX,
          nextNodeId,
          session.dialogId(),
          session.sessionId());
      SessionStore.close(session, player, SessionCloseReason.RELOAD);
      return;
    }

    Optional<DialogNodeDefinition> enteredNode =
        DialogNodeEntrance.resolve(
            definition, nextNodeId, choice.fallbackNext(), conditionContext);
    traceRejectedNode(player, session.sessionId(), session.dialogId(), nextNodeId, enteredNode);
    if (enteredNode.isEmpty()) {
      SessionStore.close(session, player, SessionCloseReason.PLAYER_CLOSED);
      return;
    }

    session.setCurrentNodeId(enteredNode.get().id());
    sendNode(
        player,
        session,
        conditionContext,
        definition,
        enteredNode.get(),
        DialogSessionPacketType.NAVIGATE_NODE);
  }

  private static void traceRejectedNode(
      ServerPlayer player,
      UUID sessionId,
      ResourceLocation dialogId,
      String requestedNodeId,
      Optional<DialogNodeDefinition> enteredNode) {
    if (enteredNode.isPresent() && enteredNode.get().id().equals(requestedNodeId)) {
      return;
    }

    SessionSupport.recordTrace(
        player,
        sessionId,
        dialogId,
        TraceEventType.CONDITION_CHECKED,
        ConditionResult.FAILED,
        "node '"
            + requestedNodeId
            + "' not available, "
            + enteredNode.map(node -> "entered '" + node.id() + "'").orElse("no fallback passed"));
  }

  private static void sendNode(
      ServerPlayer player,
      DialogSession session,
      ConditionContext conditionContext,
      DialogDefinition definition,
      DialogNodeDefinition node,
      DialogSessionPacketType packetType) {
    // Must precede DialogMemory.recordVisit, or the first visit shows the second-visit variant.
    Optional<DialogNodeVariant> variant =
        ConditionalCandidate.firstMatch(node.variants(), conditionContext);

    if (DialogMemory.recordVisit(conditionContext.playerState(), session.dialogId(), node.id())) {
      SessionSupport.recordTrace(
          player,
          session.sessionId(),
          session.dialogId(),
          TraceEventType.MEMORY_RECORDED,
          ConditionResult.NONE,
          "node '" + node.id() + "' visited");
    }

    NetworkHandlerManager.sendToPlayer(
        player,
        new DialogSessionPacket(
            session.sessionId(),
            packetType,
            packetType == DialogSessionPacketType.OPEN_DIALOG ? session.dialogId() : null,
            node.id(),
            variant.flatMap(DialogNodeVariant::speakerKey).orElse(node.speakerKey()),
            variant.map(DialogNodeVariant::textKey).orElse(node.textKey()),
            node.presentation()
                .withDefaults(definition.presentation())
                .withDefaultSizing(DialogConfig.getDialogSizing()),
            DialogChoiceProjection.project(definition, node, conditionContext),
            Map.of(),
            session.revision()));
  }
}
