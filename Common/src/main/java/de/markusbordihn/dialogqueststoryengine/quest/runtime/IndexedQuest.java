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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestAvailability;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestDisplayCatalogEntry;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestStepTrigger;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.InteractEntityStepType;
import de.markusbordihn.dialogqueststoryengine.registry.QuestStepHandler;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class IndexedQuest {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private final QuestDefinition definition;
  private final List<Step> eventSteps;
  private final Map<String, MarkerTarget> markerTargets;
  private final List<ClientMarker> availableMarkers;
  private final QuestDisplayCatalogEntry lockedCatalogEntry;
  private final Map<QuestAvailability, QuestDisplayCatalogEntry> sharedCatalogEntries;

  IndexedQuest(QuestDefinition definition, Optional<IndexedQuest> previousVersion) {
    this.definition = definition;
    this.eventSteps = eventSteps(definition);
    this.markerTargets = markerTargets(definition);
    this.availableMarkers =
        QuestMarkerDeriver.availableMarkers(definition.id(), this.markerTargets);

    QuestDisplayCatalogEntry catalogEntry = QuestDisplayCatalogService.lockedEntry(definition);
    Optional<IndexedQuest> sameDisplay =
        previousVersion.filter(previous -> previous.lockedCatalogEntry.equals(catalogEntry));
    this.lockedCatalogEntry =
        sameDisplay.map(previous -> previous.lockedCatalogEntry).orElse(catalogEntry);
    this.sharedCatalogEntries =
        sameDisplay
            .map(previous -> previous.sharedCatalogEntries)
            .orElseGet(() -> new EnumMap<>(QuestAvailability.class));
  }

  public ResourceLocation id() {
    return this.definition.id();
  }

  public QuestDefinition definition() {
    return this.definition;
  }

  public List<Step> eventSteps() {
    return this.eventSteps;
  }

  Map<String, MarkerTarget> markerTargets() {
    return this.markerTargets;
  }

  List<ClientMarker> availableMarkers() {
    return this.availableMarkers;
  }

  QuestDisplayCatalogEntry catalogEntry(
      QuestAvailability availability, List<ResourceLocation> visiblePrerequisites) {
    if (visiblePrerequisites.equals(this.lockedCatalogEntry.visiblePrerequisiteIds())) {
      return this.sharedCatalogEntries.computeIfAbsent(
          availability,
          key -> this.lockedCatalogEntry.withPlayerState(key, visiblePrerequisites));
    }

    return this.lockedCatalogEntry.withPlayerState(availability, visiblePrerequisites);
  }

  private static List<Step> eventSteps(QuestDefinition definition) {
    List<Step> steps = new ArrayList<>();
    for (RawQuestStep step : definition.logic().steps().values()) {
      QuestStepHandler handler =
          Registries.QUEST_STEPS.get(step.type()).filter(QuestStepHandler::supported).orElse(null);
      if (handler == null) {
        continue;
      }

      Set<QuestStepTrigger> triggers = triggers(definition, step, handler);
      if (!triggers.isEmpty()) {
        steps.add(new Step(step, handler, triggers));
      }
    }
    return List.copyOf(steps);
  }

  private static Set<QuestStepTrigger> triggers(
      QuestDefinition definition, RawQuestStep step, QuestStepHandler handler) {
    try {
      return Set.copyOf(handler.triggers(step));
    } catch (RuntimeException exception) {
      log.error(
          "{} Step '{}' of quest {} never progresses: {}",
          Constants.LOG_PREFIX,
          step.id(),
          definition.id(),
          exception.getMessage());
      return Set.of();
    }
  }

  private static Map<String, MarkerTarget> markerTargets(QuestDefinition definition) {
    Map<String, MarkerTarget> targets = new LinkedHashMap<>();
    for (RawQuestStep step : definition.logic().steps().values()) {
      InteractEntityStepType.target(step).ifPresent(target -> targets.put(step.id(), target));
    }
    return Collections.unmodifiableMap(targets);
  }

  public record Step(
      RawQuestStep definition, QuestStepHandler handler, Set<QuestStepTrigger> triggers) {}
}
