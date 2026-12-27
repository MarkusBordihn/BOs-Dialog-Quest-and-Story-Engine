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
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.CollectItemStepType;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.KillEntityStepType;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class QuestMarkerDeriver {

  private static final String AUTO_MARKER_NAMESPACE = "dqse_auto";
  private static final ResourceLocation EXCLAMATION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_EXCLAMATION);
  private static final ResourceLocation QUESTION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_QUESTION);

  private QuestMarkerDeriver() {}

  public static List<ClientMarker> derive(ServerPlayer player, PlayerState playerState) {
    return QuestContentIndex.current().markerQuests().stream()
        .flatMap(quest -> derive(player, playerState, quest).stream())
        .toList();
  }

  static List<ClientMarker> derive(
      ServerPlayer player, PlayerState playerState, IndexedQuest quest) {
    if (quest.markerTargets().isEmpty()
        || !QuestDisplayCatalogService.isVisible(player, playerState, quest.definition())) {
      return List.of();
    }

    return switch (QuestAvailabilityService.availabilityFor(playerState, quest.definition())) {
      case AVAILABLE -> quest.availableMarkers();
      case ACTIVE -> deriveActiveMarkers(quest, playerState.getQuest(quest.id()));
      default -> List.of();
    };
  }

  static List<ClientMarker> availableMarkers(
      ResourceLocation questId, Map<String, MarkerTarget> markerTargets) {
    return markerTargets.entrySet().stream()
        .map(
            entry ->
                autoMarker(
                    questId,
                    entry.getKey(),
                    EXCLAMATION_ITEM_ID,
                    entry.getValue(),
                    Optional.empty()))
        .toList();
  }

  private static List<ClientMarker> deriveActiveMarkers(
      IndexedQuest quest, QuestProgress questProgress) {
    Optional<MarkerStatusText> statusText =
        countableStepStatus(quest.definition(), questProgress);
    List<ClientMarker> markers = new ArrayList<>();
    quest
        .markerTargets()
        .forEach(
            (stepId, target) -> {
              StepProgress stepProgress = questProgress.steps().get(stepId);
              if (stepProgress != null && stepProgress.state() == StepState.ACTIVE) {
                markers.add(autoMarker(quest.id(), stepId, QUESTION_ITEM_ID, target, statusText));
              }
            });
    return markers;
  }

  private static Optional<MarkerStatusText> countableStepStatus(
      QuestDefinition definition, QuestProgress questProgress) {
    for (RawQuestStep step : definition.logic().steps().values()) {
      if (!CollectItemStepType.TYPE_ID.equals(step.type())
          && !KillEntityStepType.TYPE_ID.equals(step.type())) {
        continue;
      }

      StepProgress stepProgress = questProgress.steps().get(step.id());
      if (stepProgress != null && stepProgress.state() == StepState.ACTIVE) {
        return Optional.of(
            new MarkerStatusText(
                true,
                MarkerStatusText.PLACEHOLDER_CURRENT + "/" + MarkerStatusText.PLACEHOLDER_REQUIRED,
                Optional.of(definition.id()),
                Optional.of(step.id()),
                MarkerStatusText.CLIENT_DEFAULT_COLOR));
      }
    }
    return Optional.empty();
  }

  private static ClientMarker autoMarker(
      ResourceLocation questId,
      String stepId,
      ResourceLocation itemId,
      MarkerTarget target,
      Optional<MarkerStatusText> statusText) {
    ResourceLocation markerId =
        new ResourceLocation(
            AUTO_MARKER_NAMESPACE, questId.getNamespace() + "/" + questId.getPath() + "/" + stepId);
    return new ClientMarker(markerId, itemId, target, MarkerAppearance.DEFAULT, statusText);
  }
}
