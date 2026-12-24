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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogChoiceSelectedCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.DialogNodeVisitedCondition;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DialogMemoryTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "intro");
  private static final String NODE_ID = "start";

  private final PlayerState playerState = new PlayerState(UUID.randomUUID());

  @AfterEach
  void removeListeners() {
    PlayerStateEvents.clearAll();
  }

  private static DialogChoiceDefinition choice(String id, boolean once) {
    return new DialogChoiceDefinition(
        id,
        "label." + id,
        ConditionGroup.ALWAYS_TRUE,
        ActionList.EMPTY,
        Optional.empty(),
        false,
        once);
  }

  @Test
  void onceChoice_isConsumed_afterSelection() {
    DialogChoiceDefinition onceChoice = choice("ask", true);
    DialogChoiceDefinition repeatableChoice = choice("bye", false);
    assertFalse(DialogMemory.isConsumed(this.playerState, DIALOG_ID, NODE_ID, onceChoice));

    assertTrue(DialogMemory.recordSelection(this.playerState, DIALOG_ID, NODE_ID, onceChoice));
    assertFalse(DialogMemory.recordSelection(this.playerState, DIALOG_ID, NODE_ID, onceChoice));
    assertFalse(
        DialogMemory.recordSelection(this.playerState, DIALOG_ID, NODE_ID, repeatableChoice));

    assertTrue(DialogMemory.isConsumed(this.playerState, DIALOG_ID, NODE_ID, onceChoice));
    assertFalse(DialogMemory.isConsumed(this.playerState, DIALOG_ID, NODE_ID, repeatableChoice));
  }

  @Test
  void memoryConditions_followRecordedMemory() {
    ConditionContext context = ConditionContext.ofTest(this.playerState);
    DialogNodeVisitedCondition visited = new DialogNodeVisitedCondition(DIALOG_ID, NODE_ID, true);
    DialogNodeVisitedCondition notVisited =
        new DialogNodeVisitedCondition(DIALOG_ID, NODE_ID, false);
    DialogChoiceSelectedCondition selected =
        new DialogChoiceSelectedCondition(DIALOG_ID, NODE_ID, "ask", true);
    assertFalse(visited.evaluate(context));
    assertTrue(notVisited.evaluate(context));
    assertFalse(selected.evaluate(context));

    DialogMemory.recordVisit(this.playerState, DIALOG_ID, NODE_ID);
    DialogMemory.recordSelection(this.playerState, DIALOG_ID, NODE_ID, choice("ask", true));

    assertTrue(visited.evaluate(context));
    assertFalse(notVisited.evaluate(context));
    assertTrue(selected.evaluate(context));
  }

  @Test
  void recordedAndPrunedMemory_notifiesFactListeners() {
    List<String> changedFactKeys = new ArrayList<>();
    PlayerStateEvents.addFactChangedListener(
        (playerUuid, scope, key, value) -> changedFactKeys.add(key));

    DialogMemory.recordVisit(this.playerState, DIALOG_ID, NODE_ID);
    DialogMemory.recordVisit(this.playerState, DIALOG_ID, NODE_ID);
    DialogMemory.pruneUnknown(this.playerState, List.of());

    String visitKey = DialogMemoryKeys.DEFAULT.visitedNode(DIALOG_ID, NODE_ID);
    assertEquals(List.of(visitKey, visitKey), changedFactKeys);
  }

  @Test
  void pruneUnknown_keepsLoadedContentAndAuthoredFacts() {
    DialogChoiceDefinition onceChoice = choice("ask", true);
    DialogNodeDefinition node =
        new DialogNodeDefinition(NODE_ID, "speaker", "text", List.of(onceChoice));
    List<DialogDefinition> loadedDialogs =
        List.of(new DialogDefinition(DIALOG_ID, 1, NODE_ID, Map.of(NODE_ID, node)));
    this.playerState.setFact(FactScope.PLAYER, "example.known", FactValue.of(true));
    DialogMemory.recordVisit(this.playerState, DIALOG_ID, NODE_ID);
    DialogMemory.recordSelection(this.playerState, DIALOG_ID, NODE_ID, onceChoice);
    DialogMemory.recordVisit(this.playerState, DIALOG_ID, "removed_node");
    DialogMemory.recordVisit(
        this.playerState, new ResourceLocation("test", "removed_dialog"), NODE_ID);

    assertEquals(2, DialogMemory.pruneUnknown(this.playerState, loadedDialogs));

    assertEquals(3, this.playerState.factsForScope(FactScope.PLAYER).size());
    assertEquals(0, DialogMemory.pruneUnknown(this.playerState, loadedDialogs));
  }
}
