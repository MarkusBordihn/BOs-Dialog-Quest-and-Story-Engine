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

package de.markusbordihn.dialogqueststoryengine.client.marker;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

final class MarkerEntityLookup {

  private static WeakReference<ClientLevel> resolvedLevel = new WeakReference<>(null);
  private static List<ClientMarker> resolvedMarkers = List.of();
  private static long resolvedGameTime;
  private static Map<UUID, List<Entity>> entitiesByUuid = Map.of();
  private static Map<EntityType<?>, List<Entity>> entitiesByType = Map.of();

  private MarkerEntityLookup() {}

  static void resolveOncePerTick(ClientLevel level, List<ClientMarker> markers) {
    if (resolvedMarkers == markers
        && resolvedGameTime == level.getGameTime()
        && resolvedLevel.get() == level) {
      return;
    }

    resolvedLevel = new WeakReference<>(level);
    resolvedMarkers = markers;
    resolvedGameTime = level.getGameTime();
    entitiesByUuid = new HashMap<>();
    entitiesByType = new HashMap<>();
    for (ClientMarker marker : markers) {
      if (marker.target() instanceof MarkerTarget.EntityTarget entityTarget) {
        entitiesByUuid.put(entityTarget.entityId(), new ArrayList<>());
      } else if (marker.target() instanceof MarkerTarget.EntityTypeTarget entityTypeTarget) {
        entityType(entityTypeTarget)
            .ifPresent(entityType -> entitiesByType.put(entityType, new ArrayList<>()));
      }
    }
    if (entitiesByUuid.isEmpty() && entitiesByType.isEmpty()) {
      return;
    }

    LocalPlayer localPlayer = Minecraft.getInstance().player;
    for (Entity entity : level.entitiesForRendering()) {
      if (entity != localPlayer) {
        addIfNeeded(entitiesByUuid.get(entity.getUUID()), entity);
        addIfNeeded(entitiesByType.get(entity.getType()), entity);
      }
    }
  }

  static List<Entity> entitiesOf(MarkerTarget target) {
    if (target instanceof MarkerTarget.EntityTarget entityTarget) {
      return entitiesByUuid.getOrDefault(entityTarget.entityId(), List.of());
    }
    if (target instanceof MarkerTarget.EntityTypeTarget entityTypeTarget) {
      return entityType(entityTypeTarget)
          .map(entityType -> entitiesByType.getOrDefault(entityType, List.of()))
          .orElse(List.of());
    }
    return List.of();
  }

  private static Optional<EntityType<?>> entityType(MarkerTarget.EntityTypeTarget target) {
    return BuiltInRegistries.ENTITY_TYPE.getOptional(target.entityTypeId());
  }

  private static void addIfNeeded(List<Entity> entities, Entity entity) {
    if (entities != null) {
      entities.add(entity);
    }
  }
}
