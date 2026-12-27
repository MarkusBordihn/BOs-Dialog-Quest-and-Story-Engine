/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.quest.simulation;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public final class QuestChainSimulator {

  private QuestChainSimulator() {}

  public enum QuestOutcome {
    COMPLETED,
    NEVER_STARTED,
    STUCK
  }

  public record QuestSimulationResult(QuestOutcome outcome, List<String> incompleteSteps) {}

  public static Map<ResourceLocation, QuestSimulationResult> simulate(
      Collection<QuestDefinition> quests,
      Collection<DialogDefinition> dialogs,
      Collection<InteractionDefinition> interactions,
      Collection<InteractiveStoryDefinition> interactiveStories) {
    QuestReachability reachability =
        new QuestReachability(quests, dialogs, interactions, interactiveStories);
    Map<ResourceLocation, QuestSimulationResult> results = new LinkedHashMap<>();
    for (QuestDefinition quest : quests) {
      results.put(
          quest.id(),
          reachability
              .reachedQuest(quest.id())
              .map(QuestChainSimulator::resultFor)
              .orElseGet(() -> new QuestSimulationResult(QuestOutcome.NEVER_STARTED, List.of())));
    }
    return results;
  }

  private static QuestSimulationResult resultFor(ReachedQuest quest) {
    return quest.isCompleted()
        ? new QuestSimulationResult(QuestOutcome.COMPLETED, List.of())
        : new QuestSimulationResult(QuestOutcome.STUCK, quest.incompleteSteps());
  }
}
