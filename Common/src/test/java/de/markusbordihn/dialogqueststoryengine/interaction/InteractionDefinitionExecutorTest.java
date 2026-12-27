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

package de.markusbordihn.dialogqueststoryengine.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactExistsCondition;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class InteractionDefinitionExecutorTest {

  private static final ResourceLocation TEST_ID = new ResourceLocation("test", "welcome");

  private static InteractionDefinition definition(
      ConditionGroup conditions, ActionList actions, boolean once) {
    return new InteractionDefinition(
        TEST_ID,
        1,
        InteractionEventType.ON_ENTITY_INTERACT,
        InteractionBinding.UnboundBinding.INSTANCE,
        conditions,
        actions,
        once);
  }

  private static ActionList countingActions(AtomicInteger counter) {
    return new ActionList(List.of(actionContext -> counter.incrementAndGet()));
  }

  @Test
  void execute_runsActions_whenConditionsMet() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    AtomicInteger counter = new AtomicInteger();

    InteractionDefinitionExecutor.execute(
        definition(ConditionGroup.ALWAYS_TRUE, countingActions(counter), false),
        null,
        null,
        playerState);

    assertEquals(1, counter.get());
  }

  @Test
  void execute_skipsActions_whenConditionsNotMet() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    AtomicInteger counter = new AtomicInteger();
    ConditionGroup conditions =
        new ConditionGroup(
            GroupOperator.ALL,
            List.of(new FactExistsCondition(FactScope.PLAYER, "missing_fact")));

    InteractionDefinitionExecutor.execute(
        definition(conditions, countingActions(counter), false), null, null, playerState);

    assertEquals(0, counter.get());
  }

  @Test
  void execute_runsOnlyOnce_whenOnceIsSet() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    AtomicInteger counter = new AtomicInteger();
    InteractionDefinition onceDefinition =
        definition(ConditionGroup.ALWAYS_TRUE, countingActions(counter), true);

    InteractionDefinitionExecutor.execute(onceDefinition, null, null, playerState);
    InteractionDefinitionExecutor.execute(onceDefinition, null, null, playerState);

    assertEquals(1, counter.get());
    assertTrue(
        playerState.hasFact(
            FactScope.PLAYER, InteractionDefinitionExecutor.onceFactKey(TEST_ID)));
  }

  @Test
  void onceFactKey_isInternal() {
    assertTrue(
        InteractionDefinitionExecutor.onceFactKey(TEST_ID)
            .startsWith(DialogMemoryKeys.INTERNAL_PREFIX));
  }

  @Test
  void execute_doesNotConsumeOnce_whenConditionsNotMet() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    AtomicInteger counter = new AtomicInteger();
    ConditionGroup conditions =
        new ConditionGroup(
            GroupOperator.ALL, List.of(new FactExistsCondition(FactScope.PLAYER, "gate_fact")));
    InteractionDefinition onceDefinition = definition(conditions, countingActions(counter), true);

    InteractionDefinitionExecutor.execute(onceDefinition, null, null, playerState);
    assertEquals(0, counter.get());
    assertFalse(
        playerState.hasFact(
            FactScope.PLAYER, InteractionDefinitionExecutor.onceFactKey(TEST_ID)));

    playerState.setFact(FactScope.PLAYER, "gate_fact", FactValue.of(true));
    InteractionDefinitionExecutor.execute(onceDefinition, null, null, playerState);
    assertEquals(1, counter.get());
  }

  @Test
  void execute_repeats_whenOnceIsNotSet() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    AtomicInteger counter = new AtomicInteger();
    InteractionDefinition repeatableDefinition =
        definition(ConditionGroup.ALWAYS_TRUE, countingActions(counter), false);

    InteractionDefinitionExecutor.execute(repeatableDefinition, null, null, playerState);
    InteractionDefinitionExecutor.execute(repeatableDefinition, null, null, playerState);

    assertEquals(2, counter.get());
  }
}
