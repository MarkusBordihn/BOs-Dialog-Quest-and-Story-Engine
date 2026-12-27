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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.gametest.RandomQuestWorld;
import de.markusbordihn.dialogqueststoryengine.quest.step.BuiltinQuestSteps;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateCodec;
import de.markusbordihn.dialogqueststoryengine.utils.SnapshotDelta;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IncrementalQuestViewTest {

  private static final UUID PLAYER = UUID.fromString("99999999-1111-1111-1111-111111111111");
  private static final int CHANGES = 1500;
  private static final int CHANGES_PER_RELOAD = 200;
  private static final int CHANGES_PER_RELOG = 350;

  private final Map<ResourceLocation, QuestDisplayCatalogEntry> clientCatalog = new HashMap<>();
  private final Map<ResourceLocation, ClientMarker> clientMarkers = new HashMap<>();
  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @BeforeAll
  static void registerStepTypes() {
    BuiltinQuestSteps.register();
  }

  private static <V> void apply(
      Map<ResourceLocation, V> target,
      SnapshotDelta<ResourceLocation, V> delta,
      Function<V, ResourceLocation> idOf) {
    delta.removed().forEach(target::remove);
    delta.changed().forEach(value -> target.put(idOf.apply(value), value));
  }

  private static Map<ResourceLocation, QuestDisplayCatalogEntry> rebuiltCatalog(
      PlayerState playerState) {
    Map<ResourceLocation, QuestDisplayCatalogEntry> catalog = new HashMap<>();
    for (QuestDefinition definition : QuestContentRegistry.all()) {
      if (QuestDisplayCatalogService.isVisible(null, playerState, definition)) {
        List<ResourceLocation> visiblePrerequisites =
            definition.logic().prerequisites().quests().stream()
                .filter(
                    prerequisite ->
                        QuestContentRegistry.get(prerequisite)
                            .filter(
                                quest ->
                                    QuestDisplayCatalogService.isVisible(null, playerState, quest))
                            .isPresent())
                .toList();
        catalog.put(
            definition.id(),
            QuestDisplayCatalogService.lockedEntry(definition)
                .withPlayerState(
                    QuestAvailabilityService.availabilityFor(playerState, definition),
                    visiblePrerequisites));
      }
    }
    return catalog;
  }

  private static Map<ResourceLocation, ClientMarker> rebuiltMarkers(PlayerState playerState) {
    return QuestContentRegistry.all().stream()
        .flatMap(
            definition ->
                QuestMarkerDeriver.derive(
                    null, playerState, new IndexedQuest(definition, Optional.empty()))
                    .stream())
        .collect(Collectors.toMap(ClientMarker::id, Function.identity()));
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
  @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10})
  void randomChangesMatchAFullRebuild(long seed) {
    RandomQuestWorld world = new RandomQuestWorld(seed);
    QuestRegistryTestSupport.restore(world.quests());
    PlayerState playerState = new PlayerState(PLAYER);
    QuestCatalogView catalogView = new QuestCatalogView();
    QuestMarkerView markerView = new QuestMarkerView();
    int visibleEntries = 0;
    int visibleMarkers = 0;

    for (int i = 1; i <= CHANGES; i++) {
      if (i % CHANGES_PER_RELOAD == 0) {
        QuestRegistryTestSupport.restore(world.quests());
      }
      if (i % CHANGES_PER_RELOG == 0) {
        playerState = PlayerStateCodec.fromNbt(PlayerStateCodec.toNbt(playerState), PLAYER);
      }
      world.change(null, playerState);
      if (i % 3 == 0) {
        apply(
            this.clientCatalog,
            catalogView.applyStateChanges(null, playerState),
            QuestDisplayCatalogEntry::questId);
      }
      if (i % 4 == 0) {
        continue;
      }

      apply(
          this.clientCatalog,
          catalogView.applyStateAndWorldChanges(null, playerState),
          QuestDisplayCatalogEntry::questId);
      apply(
          this.clientMarkers,
          markerView.applyChanges(null, playerState, false),
          ClientMarker::id);

      assertEquals(rebuiltCatalog(playerState), this.clientCatalog, "Catalog after change " + i);
      assertEquals(rebuiltMarkers(playerState), this.clientMarkers, "Markers after change " + i);
      visibleEntries += this.clientCatalog.size();
      visibleMarkers += this.clientMarkers.size();
    }

    assertTrue(visibleEntries > 0 && visibleMarkers > 0, "Random quests must be visible");
  }

  @Test
  void unchangedStateIsNotEvaluatedAgain() {
    RandomQuestWorld world = new RandomQuestWorld(1);
    QuestRegistryTestSupport.restore(world.quests());
    PlayerState playerState = new PlayerState(PLAYER);
    QuestCatalogView catalogView = new QuestCatalogView();
    catalogView.applyStateAndWorldChanges(null, playerState);

    assertEquals(
        SnapshotDelta.empty(), catalogView.applyStateAndWorldChanges(null, playerState));
  }
}
