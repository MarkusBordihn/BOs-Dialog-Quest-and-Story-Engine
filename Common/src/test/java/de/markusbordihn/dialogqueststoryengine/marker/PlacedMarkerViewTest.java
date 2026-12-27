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

package de.markusbordihn.dialogqueststoryengine.marker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerDefinition;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerSource;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.gametest.RandomQuestWorld;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import de.markusbordihn.dialogqueststoryengine.quest.step.BuiltinQuestSteps;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlacedMarkerViewTest {

  private static final ResourceLocation OVERWORLD = new ResourceLocation("overworld");
  private static final ResourceLocation ITEM = new ResourceLocation("chest");
  private static final int MARKERS = 60;
  private static final int CHANGES = 1500;
  private static final int CHUNK_RADIUS = 4;

  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @BeforeAll
  static void registerStepTypes() {
    BuiltinQuestSteps.register();
  }

  private static MarkerDefinition marker(int number, MarkerTarget target, ConditionGroup visible) {
    return new MarkerDefinition(
        new ResourceLocation("test", "marker_" + number),
        1,
        ITEM,
        target,
        MarkerAppearance.DEFAULT,
        Optional.empty(),
        visible,
        MarkerSource.COMMAND);
  }

  private static List<MarkerDefinition> markers(RandomQuestWorld world) {
    List<MarkerDefinition> markers = new ArrayList<>();
    for (int i = 0; i < MARKERS; i++) {
      MarkerTarget target =
          i % 5 == 0
              ? new MarkerTarget.EntityTypeTarget(new ResourceLocation("villager"))
              : new MarkerTarget.BlockTarget(OVERWORLD, new BlockPos(i * 16, 64, 0));
      markers.add(marker(i, target, world.conditions()));
    }
    return markers;
  }

  private static Map<ResourceLocation, ClientMarker> rebuiltMarkers(
      List<MarkerDefinition> definitions, MarkerArea area, PlayerState playerState) {
    ConditionContext conditionContext = new ConditionContext(null, playerState, null);
    Map<ResourceLocation, ClientMarker> markers = new HashMap<>();
    for (MarkerDefinition definition : new MarkerIndex(definitions).markersIn(area)) {
      if (definition.visibilityConditions().evaluate(conditionContext)) {
        markers.put(definition.id(), definition.toClientMarker());
      }
    }
    return markers;
  }

  @BeforeEach
  void rememberQuests() {
    this.registrySnapshot = QuestRegistryTestSupport.install(Map.of());
  }

  @AfterEach
  void restoreQuests() {
    QuestRegistryTestSupport.restore(this.registrySnapshot);
  }

  @ParameterizedTest
  @ValueSource(longs = {1, 2, 3, 4, 5})
  void randomChangesAndMovesMatchAFullRebuild(long seed) {
    RandomQuestWorld world = new RandomQuestWorld(seed);
    QuestRegistryTestSupport.restore(world.quests());
    List<MarkerDefinition> definitions = markers(world);
    MarkerIndex index = new MarkerIndex(definitions);
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    PlacedMarkerView view = new PlacedMarkerView();
    Map<ResourceLocation, ClientMarker> clientMarkers = new HashMap<>();
    int visibleMarkers = 0;

    for (int i = 0; i < CHANGES; i++) {
      if (i % 400 == 399) {
        definitions = markers(world);
        index = new MarkerIndex(definitions);
      }
      world.change(null, playerState);
      MarkerArea area = new MarkerArea(OVERWORLD, new ChunkPos(i / 7 % MARKERS, 0), CHUNK_RADIUS);
      SnapshotDelta<ResourceLocation, ClientMarker> delta =
          view.applyChanges(null, playerState, index, area);
      delta.removed().forEach(clientMarkers::remove);
      delta.changed().forEach(marker -> clientMarkers.put(marker.id(), marker));

      assertEquals(
          rebuiltMarkers(definitions, area, playerState), clientMarkers, "After change " + i);
      visibleMarkers += clientMarkers.size();
    }

    assertTrue(visibleMarkers > 0, "Random markers must be visible");
  }

  @Test
  void worldConditionsOfFarAwayMarkersAreNotEvaluated() {
    WorldStateCondition farCondition =
        conditionContext -> {
          throw new AssertionError("Condition of a far away marker was evaluated");
        };
    MarkerIndex index =
        new MarkerIndex(
            List.of(
                marker(
                    0,
                    new MarkerTarget.BlockTarget(OVERWORLD, new BlockPos(16000, 64, 0)),
                    new ConditionGroup(GroupOperator.ALL, List.of(farCondition)))));
    MarkerArea area = new MarkerArea(OVERWORLD, new ChunkPos(0, 0), CHUNK_RADIUS);

    SnapshotDelta<ResourceLocation, ClientMarker> delta =
        new PlacedMarkerView()
            .applyChanges(null, new PlayerState(UUID.randomUUID()), index, area);

    assertEquals(SnapshotDelta.empty(), delta);
  }
}
