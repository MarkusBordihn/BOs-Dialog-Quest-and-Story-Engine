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

import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionBinding;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.utils.ChunkIndex;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

public final class ContentTriggerIndex {

  private static volatile ChunkIndex<InteractionDefinition> areaTriggers = new ChunkIndex<>();
  private static volatile boolean areaTriggersPresent;
  private static volatile Map<ResourceLocation, List<InteractionDefinition>> itemTriggers =
      Map.of();
  private static volatile List<InteractionDefinition> joinTriggers = List.of();

  private ContentTriggerIndex() {}

  public static void rebuild(Collection<InteractionDefinition> definitions) {
    ChunkIndex<InteractionDefinition> areas = new ChunkIndex<>();
    boolean areasPresent = false;
    Map<ResourceLocation, List<InteractionDefinition>> items = new HashMap<>();
    List<InteractionDefinition> joins = new ArrayList<>();

    for (InteractionDefinition definition : definitions) {
      if (definition.binding() instanceof InteractionBinding.AreaBinding areaBinding
          && definition.event() == InteractionEventType.ON_AREA_ENTER) {
        areas.addBox(
            areaBinding.dimension(), areaBinding.minCorner(), areaBinding.maxCorner(), definition);
        areasPresent = true;
      } else if (definition.binding() instanceof InteractionBinding.ItemBinding itemBinding
          && definition.event() == InteractionEventType.ON_ITEM_USE) {
        items.computeIfAbsent(itemBinding.itemId(), itemId -> new ArrayList<>()).add(definition);
      } else if (definition.binding() instanceof InteractionBinding.PlayerBinding
          && definition.event() == InteractionEventType.ON_PLAYER_JOIN) {
        joins.add(definition);
      }
    }

    Map<ResourceLocation, List<InteractionDefinition>> immutableItems = new HashMap<>();
    items.forEach(
        (itemId, definitionList) -> immutableItems.put(itemId, List.copyOf(definitionList)));

    areaTriggers = areas;
    areaTriggersPresent = areasPresent;
    itemTriggers = Map.copyOf(immutableItems);
    joinTriggers = List.copyOf(joins);
  }

  public static boolean hasAreaTriggers() {
    return areaTriggersPresent;
  }

  public static List<InteractionDefinition> areaTriggersAt(
      ResourceLocation dimension, BlockPos blockPos) {
    List<InteractionDefinition> containingAreas = new ArrayList<>();
    areaTriggers.forEachCandidateAt(
        dimension,
        blockPos,
        definition -> {
          if (definition.binding() instanceof InteractionBinding.AreaBinding areaBinding
              && areaBinding.contains(dimension, blockPos)) {
            containingAreas.add(definition);
          }
        });
    return containingAreas;
  }

  public static List<InteractionDefinition> itemTriggersFor(ResourceLocation itemId) {
    return itemTriggers.getOrDefault(itemId, List.of());
  }

  public static List<InteractionDefinition> joinTriggers() {
    return joinTriggers;
  }

  public static void clear() {
    areaTriggers = new ChunkIndex<>();
    areaTriggersPresent = false;
    itemTriggers = Map.of();
    joinTriggers = List.of();
  }
}
