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

package de.markusbordihn.dialogqueststoryengine.quest.step;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.CompletionPolicy;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.DisplaySection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.LogicSection;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.NarrativeMetadata;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RewardSection;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuestStepEventsTest {

  private static final ResourceLocation FIRST_QUEST = new ResourceLocation("test", "first");
  private static final ResourceLocation FOLLOW_UP_QUEST = new ResourceLocation("test", "follow_up");

  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @BeforeAll
  static void registerStepTypes() {
    BuiltinQuestSteps.register();
  }

  private static QuestDefinition manualQuest(ResourceLocation questId) {
    RawQuestStep step =
        new RawQuestStep("step", new ResourceLocation("dqse", "manual"), new JsonObject());
    return new QuestDefinition(
        questId,
        1,
        NarrativeMetadata.EMPTY,
        new DisplaySection(
            "title", "description", Optional.empty(), Optional.empty(), Optional.empty(), 0),
        new LogicSection(
            Optional.empty(),
            QuestPrerequisites.NONE,
            Map.of("step", step),
            CompletionPolicy.ALL_STEPS,
            true),
        ActionList.EMPTY,
        RewardSection.EMPTY);
  }

  @BeforeEach
  void installQuests() {
    this.registrySnapshot =
        QuestRegistryTestSupport.install(
            Map.of(
                FIRST_QUEST,
                manualQuest(FIRST_QUEST),
                FOLLOW_UP_QUEST,
                manualQuest(FOLLOW_UP_QUEST)));
  }

  @AfterEach
  void restoreQuests() {
    QuestRegistryTestSupport.restore(this.registrySnapshot);
  }

  @Test
  void questStartedByAnEventDoesNotReceiveTheSameEvent() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    ActionContext actionContext = ActionContext.ofTest(playerState);
    QuestService.startQuest(actionContext, FIRST_QUEST);
    List<ResourceLocation> notifiedQuests = new ArrayList<>();

    QuestStepEvents.dispatchActiveQuests(
        playerState,
        null,
        (handler, context) -> {
          notifiedQuests.add(context.questId());
          QuestService.startQuest(actionContext, FOLLOW_UP_QUEST);
        });

    assertEquals(List.of(FIRST_QUEST), notifiedQuests);
    assertEquals(2, playerState.allQuests().size());
  }
}
