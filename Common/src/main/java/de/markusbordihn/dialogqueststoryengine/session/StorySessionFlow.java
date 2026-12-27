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
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.debug.TraceEventType;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionType;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.message.session.OpenStorySessionPacket;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

final class StorySessionFlow {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final Set<ResourceLocation> openingStoryIds = new HashSet<>();

  private StorySessionFlow() {}

  static InteractiveStorySession open(ServerPlayer player, ResourceLocation storyId) {
    if (!openingStoryIds.add(storyId)) {
      log.error("{} Recursive story open rejected for '{}'.", Constants.LOG_PREFIX, storyId);
      return null;
    }
    try {
      return openOnce(player, storyId);
    } finally {
      openingStoryIds.remove(storyId);
    }
  }

  private static InteractiveStorySession openOnce(
      ServerPlayer player, ResourceLocation storyId) {
    Optional<InteractiveStoryDefinition> optionalDefinition =
        InteractiveStoryContentRegistry.get(storyId);
    if (optionalDefinition.isEmpty()) {
      log.warn(
          "{} openStorySession: no story found for '{}' - player {}",
          Constants.LOG_PREFIX,
          storyId,
          player.getName().getString());
      SessionSupport.warnOperator(player, "Interactive story not found: " + storyId);
      return null;
    }

    InteractiveStoryDefinition definition = optionalDefinition.get();

    SessionStore.closeExisting(
        player, SessionType.INTERACTIVE_STORY, SessionCloseReason.NEW_SESSION_OPENED);

    UUID sessionId = UUID.randomUUID();
    InteractiveStorySession session =
        new InteractiveStorySession(sessionId, player.getUUID(), storyId);
    SessionStore.register(session);

    PlayerState playerState = SessionSupport.getOrCreatePlayerState(player);
    ActionContext actionContext = SessionSupport.actionContext(player, playerState, session);

    definition.onOpen().execute(actionContext);

    if (!SessionStore.isCurrent(session)) {
      return null;
    }

    ConditionContext conditionContext = new ConditionContext(player, playerState, player.server);
    List<String> allowedChoiceIds =
        SessionSupport.filterAllowedChoiceIds(definition.choices(), conditionContext);
    Map<String, String> choiceLabels =
        SessionSupport.buildChoiceLabels(definition.choices(), allowedChoiceIds);

    NetworkHandlerManager.sendToPlayer(
        player,
        new OpenStorySessionPacket(
            sessionId,
            storyId,
            definition.displayStoryId(),
            allowedChoiceIds,
            Map.of(),
            choiceLabels,
            session.revision()));

    SessionSupport.recordTrace(
        player, session, storyId, TraceEventType.SESSION_OPENED, Optional.empty());
    return session;
  }

  static void submitChoice(ServerPlayer player, InteractiveStorySession session, String choiceId) {
    Optional<InteractiveStoryDefinition> optionalDefinition =
        InteractiveStoryContentRegistry.get(session.storyId());
    if (optionalDefinition.isEmpty()) {
      SessionStore.close(session, player, SessionCloseReason.RELOAD);
      return;
    }

    InteractiveStoryDefinition definition = optionalDefinition.get();

    Optional<InteractiveStoryChoice> optionalChoice =
        definition.choices().stream().filter(choice -> choice.id().equals(choiceId)).findFirst();
    if (optionalChoice.isEmpty()) {
      SessionSupport.reject(player, session.sessionId(), SessionRejectionReason.UNKNOWN_CHOICE);
      return;
    }

    InteractiveStoryChoice choice = optionalChoice.get();

    PlayerState playerState = SessionSupport.getOrCreatePlayerState(player);
    ConditionContext conditionContext = new ConditionContext(player, playerState, player.server);
    if (!choice.conditions().evaluate(conditionContext)) {
      SessionSupport.reject(player, session.sessionId(), SessionRejectionReason.CONDITION_FAILED);
      return;
    }

    ActionContext actionContext = SessionSupport.actionContext(player, playerState, session);
    choice.actions().execute(actionContext);

    if (!SessionStore.isCurrent(session)) {
      return;
    }
    session.bumpRevision();

    SessionStore.close(session, player, SessionCloseReason.PLAYER_CLOSED);
  }
}
