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

package de.markusbordihn.dialogqueststoryengine.state;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.client.ClientProgressState;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.network.message.session.QuestProgressSnapshotPacket;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LoginProgressSyncTest {

  private static final int QUESTS = QuestProgressSnapshotPacket.MAXIMUM_ENTRIES + 10;
  private static final StepProgress STEP = StepProgress.active(5).withProgress(2);

  private static ResourceLocation questId(int number) {
    return new ResourceLocation("test", "quest_" + number);
  }

  private static QuestProgressSnapshotPacket sendThroughBuffer(QuestProgressSnapshotPacket packet) {
    FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
    packet.write(buffer);
    return QuestProgressSnapshotPacket.create(buffer);
  }

  @AfterEach
  void clearClient() {
    ClientProgressState.clear();
  }

  @Test
  void clientReceivesEveryQuestButOnlyNeededSteps() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    for (int i = 0; i < QUESTS; i++) {
      QuestState questState = i % 2 == 0 ? QuestState.COMPLETED : QuestState.ACTIVE;
      playerState.getOrCreateQuest(questId(i), questState).putStep("step", STEP);
    }

    List<QuestProgressSnapshotPacket> packets =
        QuestProgressSnapshotPacket.paged(
            LoginProgressSync.questSnapshots(playerState, Set.of(questId(0))));
    packets.stream()
        .map(LoginProgressSyncTest::sendThroughBuffer)
        .forEach(QuestProgressSnapshotPacket::handleClient);

    assertEquals(2, packets.size());
    assertEquals(QUESTS, ClientProgressState.quests().size());
    assertEquals(STEP, ClientProgressState.quest(questId(0)).orElseThrow().steps().get("step"));
    assertEquals(STEP, ClientProgressState.quest(questId(1)).orElseThrow().steps().get("step"));
    assertTrue(ClientProgressState.quest(questId(2)).orElseThrow().steps().isEmpty());
    assertEquals(
        QuestState.COMPLETED, ClientProgressState.quest(questId(2)).orElseThrow().state());
    assertEquals(1, ClientProgressState.quest(questId(2)).orElseThrow().revision());
  }
}
