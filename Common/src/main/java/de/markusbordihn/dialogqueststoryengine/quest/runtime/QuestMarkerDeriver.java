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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerStatusText;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import de.markusbordihn.dialogqueststoryengine.data.quest.QuestAvailability;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepProgress;
import de.markusbordihn.dialogqueststoryengine.data.quest.StepState;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.RawQuestStep;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.CollectItemStepType;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.InteractEntityStepType;
import de.markusbordihn.dialogqueststoryengine.quest.step.types.KillEntityStepType;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.QuestProgress;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class QuestMarkerDeriver {

  private static final String FIELD_TARGET = "target";
  private static final String AUTO_MARKER_NAMESPACE = "dqse_auto";
  private static final ResourceLocation EXCLAMATION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_EXCLAMATION);
  private static final ResourceLocation QUESTION_ITEM_ID =
      new ResourceLocation(Constants.MOD_ID, Constants.MARKER_QUESTION);

  private QuestMarkerDeriver() {}

  public static List<ClientMarker> derive(ServerPlayer player, PlayerState playerState) {
    List<ClientMarker> markers = new ArrayList<>();
    for (QuestDefinition definition : QuestContentRegistry.all()) {
      if (!QuestDisplayCatalogService.isVisible(player, playerState, definition)) {
        continue;
      }

      QuestAvailability availability =
          QuestAvailabilityService.availabilityFor(playerState, definition);
      if (availability == QuestAvailability.AVAILABLE) {
        deriveAvailableMarkers(definition, markers);
      } else if (availability == QuestAvailability.ACTIVE) {
        deriveActiveMarkers(definition, playerState.getQuest(definition.id()), markers);
      }
    }
    return markers;
  }

  private static void deriveAvailableMarkers(
      QuestDefinition definition, List<ClientMarker> markers) {
    for (RawQuestStep step : definition.logic().steps().values()) {
      MarkerTarget target = interactStepTarget(step);
      if (target != null) {
        markers.add(
            autoMarker(definition.id(), step.id(), EXCLAMATION_ITEM_ID, target, Optional.empty()));
      }
    }
  }

  private static void deriveActiveMarkers(
      QuestDefinition definition, QuestProgress questProgress, List<ClientMarker> markers) {
    if (questProgress == null) {
      return;
    }

    Optional<MarkerStatusText> statusText = countableStepStatus(definition, questProgress);
    for (RawQuestStep step : definition.logic().steps().values()) {
      StepProgress stepProgress = questProgress.steps().get(step.id());
      if (stepProgress == null || stepProgress.state() != StepState.ACTIVE) {
        continue;
      }

      MarkerTarget target = interactStepTarget(step);
      if (target != null) {
        markers.add(autoMarker(definition.id(), step.id(), QUESTION_ITEM_ID, target, statusText));
      }
    }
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

  private static MarkerTarget interactStepTarget(RawQuestStep step) {
    if (!InteractEntityStepType.TYPE_ID.equals(step.type())) {
      return null;
    }

    JsonObject jsonObject = step.typeSpecificJson();
    if (!jsonObject.has(FIELD_TARGET) || !jsonObject.get(FIELD_TARGET).isJsonPrimitive()) {
      return null;
    }

    String targetSpec = jsonObject.get(FIELD_TARGET).getAsString();
    try {
      return new MarkerTarget.EntityTarget(UUID.fromString(targetSpec));
    } catch (IllegalArgumentException notAUuid) {
      ResourceLocation entityTypeId = ResourceLocation.tryParse(targetSpec);
      return entityTypeId != null ? new MarkerTarget.EntityTypeTarget(entityTypeId) : null;
    }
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
