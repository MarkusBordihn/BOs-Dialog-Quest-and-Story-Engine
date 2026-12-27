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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateChanges;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

final class AffectedQuestTracker {

  private final Set<WorldStateCondition> fulfilledWorldStates = new HashSet<>();
  private PlayerState playerState;
  private PlayerStateChanges changes;
  private QuestContentIndex index;

  boolean isOutdated(PlayerState currentPlayerState) {
    return this.playerState != currentPlayerState || this.index != QuestContentIndex.current();
  }

  QuestContentIndex index() {
    return this.index;
  }

  void restart(ServerPlayer player, PlayerState currentPlayerState) {
    this.stop();
    this.playerState = currentPlayerState;
    this.changes = currentPlayerState.startRecordingChanges();
    this.index = QuestContentIndex.current();
    this.fulfilledWorldStates.clear();
    this.collectFlippedWorldStates(player, new HashSet<>());
  }

  void stop() {
    if (this.playerState != null) {
      this.playerState.stopRecordingChanges(this.changes);
    }
    this.playerState = null;
    this.index = null;
  }

  Set<IndexedQuest> drainStateChanges(ServerPlayer player) {
    Set<IndexedQuest> affected = this.drainRecordedChanges();
    if (!affected.isEmpty()) {
      this.collectFlippedWorldStates(player, affected);
    }
    return affected;
  }

  Set<IndexedQuest> drainStateAndWorldChanges(ServerPlayer player) {
    Set<IndexedQuest> affected = this.drainRecordedChanges();
    this.collectFlippedWorldStates(player, affected);
    return affected;
  }

  private Set<IndexedQuest> drainRecordedChanges() {
    Set<IndexedQuest> affected = new LinkedHashSet<>();
    for (StateDependency change : this.changes.drain()) {
      affected.addAll(this.index.questsDependingOn(change));
    }
    return affected;
  }

  private void collectFlippedWorldStates(ServerPlayer player, Set<IndexedQuest> affected) {
    if (this.index.worldStateConditions().isEmpty()) {
      return;
    }

    ConditionContext conditionContext =
        new ConditionContext(player, this.playerState, player == null ? null : player.server);
    for (WorldStateCondition condition : this.index.worldStateConditions()) {
      boolean flipped =
          condition.evaluate(conditionContext)
              ? this.fulfilledWorldStates.add(condition)
              : this.fulfilledWorldStates.remove(condition);
      if (flipped) {
        affected.addAll(this.index.questsDependingOn(condition));
      }
    }
  }
}
