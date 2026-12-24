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

package de.markusbordihn.dialogqueststoryengine.quest.simulation;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.AdvanceQuestStepAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.CompleteQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.SetFactAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.StartQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogChoiceSelectedCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogNodeVisitedCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactCompareCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactEqualsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactExistsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.StoryReadCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.StoryUnlockedCondition;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.ManualStepType;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

/**
 * Optimistic model: world-driven steps (collect/kill/interact/location) and inventory/permission
 * conditions are treated as satisfiable, and facts that no content sets are assumed to be settable
 * externally. Mutually exclusive branches are not analysed.
 *
 * <p>The passed quest definitions must also be present in {@code QuestContentRegistry}, because the
 * quest runtime resolves steps and prerequisites from there.
 */
public final class QuestChainSimulator {

  private static final int MAX_ROUNDS = 64;
  private static final UUID SIMULATION_UUID =
      UUID.nameUUIDFromBytes("dqse-quest-chain-simulation".getBytes(StandardCharsets.UTF_8));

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
      Collection<InteractionDefinition> interactions) {
    PlayerState playerState = new PlayerState(SIMULATION_UUID);
    ActionContext simulationContext =
        new ActionContext(null, playerState, null, "quest-chain-simulation", Optional.empty());
    ConditionContext conditionContext = new ConditionContext(null, playerState, null);

    Map<ResourceLocation, QuestDefinition> questsById = new LinkedHashMap<>();
    quests.forEach(definition -> questsById.put(definition.id(), definition));
    Map<ResourceLocation, DialogDefinition> dialogsById = new LinkedHashMap<>();
    dialogs.forEach(definition -> dialogsById.put(definition.id(), definition));

    Map<String, String> appliedFacts = new TreeMap<>();
    String fingerprint = "";
    for (int round = 0; round < MAX_ROUNDS; round++) {
      satisfyWorldDrivenSteps(questsById, playerState, simulationContext);
      applyReachableContent(
          interactions,
          dialogsById,
          playerState,
          simulationContext,
          conditionContext,
          appliedFacts);

      String updatedFingerprint = fingerprint(playerState, questsById, appliedFacts);
      if (updatedFingerprint.equals(fingerprint)) {
        break;
      }
      fingerprint = updatedFingerprint;
    }

    Map<ResourceLocation, QuestSimulationResult> results = new LinkedHashMap<>();
    for (QuestDefinition definition : questsById.values()) {
      results.put(definition.id(), resultFor(playerState, definition));
    }
    return results;
  }

  private static QuestSimulationResult resultFor(
      PlayerState playerState, QuestDefinition definition) {
    QuestProgress questProgress = playerState.getQuest(definition.id());
    if (questProgress == null) {
      return new QuestSimulationResult(QuestOutcome.NEVER_STARTED, List.of());
    }

    if (questProgress.state() == QuestState.COMPLETED) {
      return new QuestSimulationResult(QuestOutcome.COMPLETED, List.of());
    }

    List<String> incompleteSteps = new ArrayList<>();
    for (Map.Entry<String, StepProgress> stepEntry : questProgress.steps().entrySet()) {
      if (stepEntry.getValue().state() != StepState.COMPLETED) {
        incompleteSteps.add(stepEntry.getKey());
      }
    }
    return new QuestSimulationResult(QuestOutcome.STUCK, incompleteSteps);
  }

  private static void satisfyWorldDrivenSteps(
      Map<ResourceLocation, QuestDefinition> questsById,
      PlayerState playerState,
      ActionContext simulationContext) {
    for (ResourceLocation questId : List.copyOf(playerState.allQuests().keySet())) {
      QuestProgress questProgress = playerState.getQuest(questId);
      QuestDefinition definition = questsById.get(questId);
      if (questProgress == null
          || definition == null
          || questProgress.state() != QuestState.ACTIVE) {
        continue;
      }

      for (RawQuestStep step : definition.logic().steps().values()) {
        StepProgress stepProgress = questProgress.steps().get(step.id());
        if (stepProgress == null
            || stepProgress.state() != StepState.ACTIVE
            || ManualStepType.TYPE_ID.equals(step.type())) {
          continue;
        }

        QuestService.setStepProgress(
            simulationContext, questId, step.id(), Math.max(1, stepProgress.required()));
      }
    }
  }

  private static void applyReachableContent(
      Collection<InteractionDefinition> interactions,
      Map<ResourceLocation, DialogDefinition> dialogsById,
      PlayerState playerState,
      ActionContext simulationContext,
      ConditionContext conditionContext,
      Map<String, String> appliedFacts) {
    Deque<ResourceLocation> dialogQueue = new ArrayDeque<>();
    Set<ResourceLocation> queuedDialogs = new HashSet<>();

    for (InteractionDefinition definition : interactions) {
      if (!optimisticEvaluate(definition.conditions(), playerState, conditionContext)) {
        continue;
      }
      applyActions(definition.actions(), simulationContext, appliedFacts);
      collectOpenedDialogs(definition.actions(), dialogQueue, queuedDialogs);
      for (DialogEntry entry : definition.dialogs()) {
        if (optimisticEvaluate(entry.conditions(), playerState, conditionContext)
            && queuedDialogs.add(entry.dialogId())) {
          dialogQueue.add(entry.dialogId());
        }
      }
    }

    while (!dialogQueue.isEmpty()) {
      DialogDefinition dialog = dialogsById.get(dialogQueue.poll());
      if (dialog == null) {
        continue;
      }

      Deque<String> nodeQueue = new ArrayDeque<>();
      Set<String> visitedNodes = new HashSet<>();
      nodeQueue.add(dialog.startNode());
      visitedNodes.add(dialog.startNode());
      while (!nodeQueue.isEmpty()) {
        DialogNodeDefinition node = dialog.nodes().get(nodeQueue.poll());
        if (node == null) {
          continue;
        }

        node.fallbackNext().filter(visitedNodes::add).ifPresent(nodeQueue::add);
        if (!optimisticEvaluate(node.conditions(), playerState, conditionContext)) {
          continue;
        }

        for (DialogChoiceDefinition choice : node.choices()) {
          if (!optimisticEvaluate(choice.conditions(), playerState, conditionContext)) {
            continue;
          }
          applyActions(choice.actions(), simulationContext, appliedFacts);
          collectOpenedDialogs(choice.actions(), dialogQueue, queuedDialogs);
          choice
              .next()
              .filter(visitedNodes::add)
              .ifPresent(nodeQueue::add);
          choice.fallbackNext().filter(visitedNodes::add).ifPresent(nodeQueue::add);
        }
      }
    }
  }

  private static void applyActions(
      ActionList actionList, ActionContext simulationContext, Map<String, String> appliedFacts) {
    for (Action action : actionList.actions()) {
      if (action instanceof SetFactAction setFactAction) {
        appliedFacts.put(setFactAction.fact(), String.valueOf(setFactAction.value()));
        action.execute(simulationContext);
      } else if (action instanceof StartQuestAction
          || action instanceof CompleteQuestAction
          || action instanceof AdvanceQuestStepAction) {
        action.execute(simulationContext);
      }
    }
  }

  private static void collectOpenedDialogs(
      ActionList actionList, Deque<ResourceLocation> dialogQueue, Set<ResourceLocation> queued) {
    for (Action action : actionList.actions()) {
      if (action instanceof OpenDialogAction openDialogAction
          && queued.add(openDialogAction.dialogId())) {
        dialogQueue.add(openDialogAction.dialogId());
      }
    }
  }

  private static boolean optimisticEvaluate(
      Condition condition, PlayerState playerState, ConditionContext conditionContext) {
    if (condition instanceof ConditionGroup group) {
      return switch (group.operator()) {
        case ALL ->
            group.members().stream()
                .allMatch(member -> optimisticEvaluate(member, playerState, conditionContext));
        case ANY ->
            group.members().stream()
                .anyMatch(member -> optimisticEvaluate(member, playerState, conditionContext));
      };
    }

    if (condition instanceof WorldStateCondition
        || condition instanceof DialogNodeVisitedCondition
        || condition instanceof DialogChoiceSelectedCondition
        || condition instanceof StoryReadCondition
        || condition instanceof StoryUnlockedCondition) {
      return true;
    }

    if (condition instanceof FactEqualsCondition factEquals
        && !playerState.hasFact(factEquals.scope(), factEquals.fact())) {
      return true;
    }
    if (condition instanceof FactExistsCondition factExists
        && !playerState.hasFact(factExists.scope(), factExists.fact())) {
      return true;
    }
    if (condition instanceof FactCompareCondition factCompare
        && !playerState.hasFact(factCompare.scope(), factCompare.fact())) {
      return true;
    }

    return condition.evaluate(conditionContext);
  }

  private static String fingerprint(
      PlayerState playerState,
      Map<ResourceLocation, QuestDefinition> questsById,
      Map<String, String> appliedFacts) {
    Map<String, String> questStates = new TreeMap<>();
    for (ResourceLocation questId : questsById.keySet()) {
      QuestProgress questProgress = playerState.getQuest(questId);
      if (questProgress == null) {
        continue;
      }

      Map<String, String> stepStates = new TreeMap<>();
      questProgress
          .steps()
          .forEach(
              (stepId, stepProgress) ->
                  stepStates.put(
                      stepId, stepProgress.state() + ":" + stepProgress.progress()));
      questStates.put(questId.toString(), questProgress.state() + stepStates.toString());
    }
    return questStates + "|" + appliedFacts;
  }
}
