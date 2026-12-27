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

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.DialogEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.PrerequisiteMode;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestPrerequisites;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryChoice;
import de.markusbordihn.dialogqueststoryengine.data.story.InteractiveStoryDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.AdvanceQuestStepAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.CompleteQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.FailQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenDialogAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.OpenStoryAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.SetFactAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.StartQuestAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactCompareCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactEqualsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStateCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.QuestStepStateCondition;
import de.markusbordihn.dialogqueststoryengine.validation.ContentActions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

final class QuestReachability {

  private final Map<ResourceLocation, QuestDefinition> quests = new LinkedHashMap<>();
  private final Map<ResourceLocation, DialogDefinition> dialogs = new HashMap<>();
  private final Map<ResourceLocation, InteractiveStoryDefinition> interactiveStories =
      new HashMap<>();
  private final Map<String, Set<FactValue>> factValuesSetByContent = new HashMap<>();
  private final Map<ResourceLocation, ReachedQuest> reachedQuests = new HashMap<>();
  private final Map<ResourceLocation, List<Gate>> gatesByQuest = new HashMap<>();
  private final Set<ResourceLocation> openedDialogs = new HashSet<>();
  private final Set<ResourceLocation> openedStories = new HashSet<>();
  private final Deque<Runnable> pending = new ArrayDeque<>();

  QuestReachability(
      Collection<QuestDefinition> quests,
      Collection<DialogDefinition> dialogs,
      Collection<InteractionDefinition> interactions,
      Collection<InteractiveStoryDefinition> interactiveStories) {
    quests.forEach(quest -> this.quests.put(quest.id(), quest));
    dialogs.forEach(dialog -> this.dialogs.put(dialog.id(), dialog));
    interactiveStories.forEach(story -> this.interactiveStories.put(story.id(), story));
    ContentActions.visitAll(
        quests,
        dialogs,
        interactions,
        interactiveStories,
        (action, contentType, contentId, fieldPath) -> {
          if (action instanceof SetFactAction setFact) {
            this.factValuesSetByContent
                .computeIfAbsent(setFact.fact(), fact -> new HashSet<>())
                .add(setFact.value());
          }
        });

    interactions.forEach(this::trigger);
    while (!this.pending.isEmpty()) {
      this.pending.poll().run();
    }
  }

  Optional<ReachedQuest> reachedQuest(ResourceLocation questId) {
    return Optional.ofNullable(this.reachedQuests.get(questId));
  }

  private void trigger(InteractionDefinition interaction) {
    this.whenSatisfied(
        interaction.conditions(),
        () -> {
          this.apply(interaction.actions());
          for (DialogEntry entry : interaction.dialogs()) {
            this.whenSatisfied(entry.conditions(), () -> this.openDialog(entry.dialogId()));
          }
        });
  }

  private void apply(ActionList actions) {
    for (Action action : actions.actions()) {
      if (action instanceof StartQuestAction startQuest) {
        this.startQuestWhenAvailable(startQuest.questId());
      } else if (action instanceof CompleteQuestAction completeQuest) {
        this.changeQuest(completeQuest.questId(), quest -> true, ReachedQuest::complete);
      } else if (action instanceof FailQuestAction failQuest) {
        this.changeQuest(failQuest.questId(), quest -> true, ReachedQuest::fail);
      } else if (action instanceof AdvanceQuestStepAction advanceStep) {
        this.changeQuest(
            advanceStep.questId(),
            quest -> quest.isActiveStep(advanceStep.stepId()),
            quest -> quest.completeStep(advanceStep.stepId()));
      } else if (action instanceof OpenDialogAction openDialog) {
        this.openDialog(openDialog.dialogId());
      } else if (action instanceof OpenStoryAction openStory) {
        this.openStory(openStory.storyId());
      }
    }
  }

  private void startQuestWhenAvailable(ResourceLocation questId) {
    QuestDefinition definition = this.quests.get(questId);
    if (definition == null) {
      return;
    }

    QuestPrerequisites prerequisites = definition.logic().prerequisites();
    this.when(
        () -> this.areMet(prerequisites),
        prerequisites.quests(),
        () -> {
          if (this.reachedQuests.containsKey(questId)) {
            return;
          }

          ReachedQuest quest = new ReachedQuest(definition);
          this.reachedQuests.put(questId, quest);
          this.publishChange(quest, false);
        });
  }

  private boolean areMet(QuestPrerequisites prerequisites) {
    Predicate<ResourceLocation> isCompleted =
        questId -> this.reachedQuest(questId).filter(ReachedQuest::isCompleted).isPresent();
    List<ResourceLocation> requiredQuests = prerequisites.quests();
    return requiredQuests.isEmpty()
        || (prerequisites.mode() == PrerequisiteMode.ANY
            ? requiredQuests.stream().anyMatch(isCompleted)
            : requiredQuests.stream().allMatch(isCompleted));
  }

  private void changeQuest(
      ResourceLocation questId,
      Predicate<ReachedQuest> applicable,
      Consumer<ReachedQuest> change) {
    this.when(
        () -> this.reachedQuest(questId).filter(applicable).isPresent(),
        List.of(questId),
        () -> {
          ReachedQuest quest = this.reachedQuests.get(questId);
          boolean completedBefore = quest.isCompleted();
          change.accept(quest);
          this.publishChange(quest, completedBefore);
        });
  }

  private void publishChange(ReachedQuest quest, boolean completedBefore) {
    if (quest.isCompleted() && !completedBefore) {
      this.apply(quest.definition().onComplete());
    }
    this.gatesByQuest.getOrDefault(quest.definition().id(), List.of()).forEach(this.pending::add);
  }

  private void openDialog(ResourceLocation dialogId) {
    DialogDefinition dialog = this.dialogs.get(dialogId);
    if (dialog != null && this.openedDialogs.add(dialogId)) {
      this.enterNode(dialog, dialog.startNode(), new HashSet<>());
    }
  }

  private void openStory(ResourceLocation storyId) {
    InteractiveStoryDefinition story = this.interactiveStories.get(storyId);
    if (story == null || !this.openedStories.add(storyId)) {
      return;
    }

    this.apply(story.onOpen());
    for (InteractiveStoryChoice choice : story.choices()) {
      this.whenSatisfied(choice.conditions(), () -> this.apply(choice.actions()));
    }
  }

  private void enterNode(DialogDefinition dialog, String nodeId, Set<String> enteredNodes) {
    DialogNodeDefinition node = dialog.nodes().get(nodeId);
    if (node == null || !enteredNodes.add(nodeId)) {
      return;
    }

    Consumer<String> enterLater =
        targetNodeId -> this.pending.add(() -> this.enterNode(dialog, targetNodeId, enteredNodes));
    node.fallbackNext().ifPresent(enterLater);
    this.whenSatisfied(
        node.conditions(),
        () -> {
          for (DialogChoiceDefinition choice : node.choices()) {
            this.whenSatisfied(
                choice.conditions(),
                () -> {
                  this.apply(choice.actions());
                  choice.next().ifPresent(enterLater);
                  choice.fallbackNext().ifPresent(enterLater);
                });
          }
        });
  }

  private void whenSatisfied(ConditionGroup conditions, Runnable onOpen) {
    List<ResourceLocation> referencedQuests =
        conditions
            .leafConditions()
            .map(QuestReachability::referencedQuest)
            .flatMap(Optional::stream)
            .distinct()
            .toList();
    this.when(() -> this.isSatisfiable(conditions), referencedQuests, onOpen);
  }

  private static Optional<ResourceLocation> referencedQuest(Condition condition) {
    if (condition instanceof QuestStateCondition questState) {
      return Optional.of(questState.questId());
    }

    return condition instanceof QuestStepStateCondition stepState
        ? Optional.of(stepState.questId())
        : Optional.empty();
  }

  private void when(
      BooleanSupplier requirement, Collection<ResourceLocation> dependsOn, Runnable onOpen) {
    Gate gate = new Gate(requirement, onOpen);
    dependsOn.forEach(
        questId ->
            this.gatesByQuest.computeIfAbsent(questId, key -> new ArrayList<>()).add(gate));
    this.pending.add(gate);
  }

  private boolean isSatisfiable(Condition condition) {
    if (condition instanceof ConditionGroup group) {
      return switch (group.operator()) {
        case ALL -> group.members().stream().allMatch(this::isSatisfiable);
        case ANY -> group.members().stream().anyMatch(this::isSatisfiable);
      };
    }

    if (condition instanceof QuestStateCondition questState) {
      return questState.expectedState() == QuestState.NOT_STARTED
          || this.reachedQuest(questState.questId())
              .filter(quest -> quest.hasReached(questState.expectedState()))
              .isPresent();
    }

    if (condition instanceof QuestStepStateCondition stepState) {
      return this.reachedQuest(stepState.questId())
          .filter(quest -> quest.hasReached(stepState.stepId(), stepState.expectedState()))
          .isPresent();
    }

    if (condition instanceof FactEqualsCondition factEquals) {
      return this.isFactReachable(factEquals.fact(), factEquals.expectedValue()::equals);
    }

    if (condition instanceof FactCompareCondition factCompare) {
      return this.isFactReachable(factCompare.fact(), factCompare::matches);
    }

    return condition != Condition.NEVER;
  }

  private boolean isFactReachable(String fact, Predicate<FactValue> expected) {
    Set<FactValue> values = this.factValuesSetByContent.get(fact);
    return values == null || values.stream().anyMatch(expected);
  }

  private static final class Gate implements Runnable {

    private final BooleanSupplier requirement;
    private final Runnable onOpen;
    private boolean open;

    private Gate(BooleanSupplier requirement, Runnable onOpen) {
      this.requirement = requirement;
      this.onOpen = onOpen;
    }

    @Override
    public void run() {
      if (!this.open && this.requirement.getAsBoolean()) {
        this.open = true;
        this.onOpen.run();
      }
    }
  }
}
