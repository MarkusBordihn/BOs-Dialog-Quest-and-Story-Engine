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

package de.markusbordihn.dialogqueststoryengine.interaction.trigger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ContentTriggerIndexTest {

  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");
  private static final ResourceLocation COMPASS = new ResourceLocation("minecraft", "compass");

  @AfterEach
  void clearIndex() {
    ContentTriggerIndex.clear();
  }

  private static InteractionDefinition definition(
      String path, InteractionEventType event, InteractionBinding binding) {
    return new InteractionDefinition(
        new ResourceLocation("test", path),
        1,
        event,
        binding,
        ConditionGroup.ALWAYS_TRUE,
        ActionList.EMPTY,
        false);
  }

  @Test
  void rebuildClassifiesTriggersByBinding() {
    InteractionDefinition areaDefinition =
        definition(
            "area",
            InteractionEventType.ON_AREA_ENTER,
            new InteractionBinding.AreaBinding(
                OVERWORLD, new BlockPos(0, 0, 0), new BlockPos(10, 10, 10)));
    InteractionDefinition itemDefinition =
        definition(
            "item",
            InteractionEventType.ON_ITEM_USE,
            new InteractionBinding.ItemBinding(COMPASS));
    InteractionDefinition joinDefinition =
        definition(
            "join", InteractionEventType.ON_PLAYER_JOIN, new InteractionBinding.PlayerBinding());
    InteractionDefinition entityDefinition =
        definition(
            "entity",
            InteractionEventType.ON_ENTITY_INTERACT,
            InteractionBinding.UnboundBinding.INSTANCE);

    ContentTriggerIndex.rebuild(
        List.of(areaDefinition, itemDefinition, joinDefinition, entityDefinition));

    assertTrue(ContentTriggerIndex.hasAreaTriggers());
    assertEquals(
        List.of(areaDefinition),
        ContentTriggerIndex.areaTriggersAt(OVERWORLD, new BlockPos(10, 10, 10)));
    assertEquals(
        List.of(), ContentTriggerIndex.areaTriggersAt(OVERWORLD, new BlockPos(11, 10, 10)));
    assertEquals(List.of(itemDefinition), ContentTriggerIndex.itemTriggersFor(COMPASS));
    assertEquals(List.of(joinDefinition), ContentTriggerIndex.joinTriggers());
    assertTrue(
        ContentTriggerIndex.itemTriggersFor(new ResourceLocation("minecraft", "stick")).isEmpty());
  }

  @Test
  void clearRemovesAllTriggers() {
    ContentTriggerIndex.rebuild(
        List.of(
            definition(
                "join",
                InteractionEventType.ON_PLAYER_JOIN,
                new InteractionBinding.PlayerBinding())));
    assertFalse(ContentTriggerIndex.joinTriggers().isEmpty());

    ContentTriggerIndex.clear();

    assertTrue(ContentTriggerIndex.joinTriggers().isEmpty());
    assertFalse(ContentTriggerIndex.hasAreaTriggers());
  }

  @Test
  void areaBindingContainsChecksDimensionAndBounds() {
    InteractionBinding.AreaBinding area =
        new InteractionBinding.AreaBinding(
            OVERWORLD, new BlockPos(100, 60, 100), new BlockPos(120, 80, 120));

    assertTrue(area.contains(OVERWORLD, new BlockPos(110, 70, 110)));
    assertTrue(area.contains(OVERWORLD, new BlockPos(100, 60, 100)));
    assertTrue(area.contains(OVERWORLD, new BlockPos(120, 80, 120)));
    assertFalse(area.contains(OVERWORLD, new BlockPos(121, 70, 110)));
    assertFalse(
        area.contains(
            new ResourceLocation("minecraft", "the_nether"), new BlockPos(110, 70, 110)));
  }
}
