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

package de.markusbordihn.dialogqueststoryengine.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestTestFixtures;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.RewardClaimState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestDeltaPacket;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestChangeResult;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ClientProgressStateTest {

  private static final ResourceLocation QUEST_ID = new ResourceLocation("test", "quest");

  private static void applyDelta(QuestChangeResult change) {
    ClientProgressState.apply(
        new QuestDeltaPacket(
            change.questId(),
            change.questProgress().state(),
            change.changedSteps(),
            change.questProgress().rewardClaimState(),
            change.questProgress().revision()));
  }

  @AfterEach
  void tearDown() {
    ClientProgressState.clear();
    PlayerStateEvents.clearAll();
    QuestTestFixtures.clear();
  }

  @Test
  void staleQuestDeltaDoesNotOverwriteNewerState() {
    ClientProgressState.apply(
        new QuestDeltaPacket(
            QUEST_ID,
            QuestState.ACTIVE,
            Map.of("step", StepProgress.active(5)),
            RewardClaimState.NONE,
            2));
    ClientProgressState.apply(
        new QuestDeltaPacket(QUEST_ID, QuestState.COMPLETED, Map.of(), RewardClaimState.NONE, 1));

    ClientProgressState.ClientQuestProgress progress = ClientProgressState.quests().get(QUEST_ID);
    assertEquals(QuestState.ACTIVE, progress.state());
    assertEquals(2, progress.revision());
  }

  @Test
  void clientFollowsRestartAfterFailure() {
    QuestTestFixtures.install(QUEST_ID);
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    ActionContext actionContext = ActionContext.ofTest(playerState);
    PlayerStateEvents.addQuestChangedListener((playerUuid, change) -> applyDelta(change));

    QuestService.startQuest(playerState, QUEST_ID);
    QuestService.failQuest(actionContext, QUEST_ID);
    assertEquals(QuestState.FAILED, ClientProgressState.quests().get(QUEST_ID).state());

    QuestService.startQuest(playerState, QUEST_ID);
    assertEquals(QuestState.ACTIVE, ClientProgressState.quests().get(QUEST_ID).state());
  }

  @Test
  void clientFollowsQuestReset() {
    QuestTestFixtures.install(QUEST_ID);
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    PlayerStateEvents.addQuestChangedListener((playerUuid, change) -> applyDelta(change));
    QuestService.startQuest(playerState, QUEST_ID);
    QuestService.completeQuest(ActionContext.ofTest(playerState), QUEST_ID);

    QuestService.resetQuest(playerState, QUEST_ID);
    assertTrue(ClientProgressState.quests().isEmpty());

    QuestService.startQuest(playerState, QUEST_ID);
    assertEquals(QuestState.ACTIVE, ClientProgressState.quests().get(QUEST_ID).state());
  }

  @Test
  void restartDropsStepsOfThePreviousRun() {
    ClientProgressState.apply(
        new QuestDeltaPacket(
            QUEST_ID,
            QuestState.FAILED,
            Map.of("removed_step", StepProgress.active(5)),
            RewardClaimState.NONE,
            1));
    Map<String, StepProgress> restartedSteps = Map.of("step", StepProgress.active(5));
    ClientProgressState.apply(
        new QuestDeltaPacket(
            QUEST_ID, QuestState.ACTIVE, restartedSteps, RewardClaimState.NONE, 2));

    assertEquals(restartedSteps, ClientProgressState.quests().get(QUEST_ID).steps());
  }
}
