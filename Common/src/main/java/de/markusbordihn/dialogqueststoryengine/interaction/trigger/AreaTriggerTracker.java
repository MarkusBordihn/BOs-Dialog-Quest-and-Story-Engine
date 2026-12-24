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

import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionDefinitionExecutor;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class AreaTriggerTracker {

  private static final Map<UUID, Set<ResourceLocation>> insideAreasByPlayer = new HashMap<>();

  private AreaTriggerTracker() {}

  public static void handleBlockChange(
      ServerPlayer player, ResourceLocation dimension, BlockPos blockPos) {
    handleBlockChange(
        player.getUUID(),
        dimension,
        blockPos,
        definition -> InteractionDefinitionExecutor.execute(definition, player, player.server));
  }

  public static void handleBlockChange(
      UUID playerUuid,
      ResourceLocation dimension,
      BlockPos blockPos,
      Consumer<InteractionDefinition> onAreaEntered) {
    Set<ResourceLocation> previousAreaIds = insideAreasByPlayer.getOrDefault(playerUuid, Set.of());
    List<InteractionDefinition> currentAreas =
        ContentTriggerIndex.areaTriggersAt(dimension, blockPos);
    if (currentAreas.isEmpty()) {
      insideAreasByPlayer.remove(playerUuid);
      return;
    }

    Set<ResourceLocation> currentAreaIds = new HashSet<>();
    for (InteractionDefinition definition : currentAreas) {
      currentAreaIds.add(definition.id());
    }
    insideAreasByPlayer.put(playerUuid, currentAreaIds);

    for (InteractionDefinition definition : currentAreas) {
      if (!previousAreaIds.contains(definition.id())) {
        onAreaEntered.accept(definition);
      }
    }
  }

  public static void rememberStartPosition(
      UUID playerUuid, ResourceLocation dimension, BlockPos blockPos) {
    handleBlockChange(playerUuid, dimension, blockPos, definition -> {});
  }

  public static void forget(UUID playerUuid) {
    insideAreasByPlayer.remove(playerUuid);
  }

  public static void clearAll() {
    insideAreasByPlayer.clear();
  }
}
