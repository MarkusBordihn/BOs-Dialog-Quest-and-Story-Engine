/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.validation;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentRegistry;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

public final class WandBindingValidator implements ContentValidator {

  private static final ResourceLocation WAND_BINDING_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "wand_binding");

  static boolean isWandBindingIssue(ContentIssue issue) {
    return WAND_BINDING_ID.equals(issue.id());
  }

  @Override
  public ContentType contentType() {
    return ContentType.INTERACTION;
  }

  @Override
  public List<ContentIssue> validate() {
    MinecraftServer server = ServerEvents.getServer();
    if (server == null || server.overworld() == null) {
      return List.of();
    }

    return validateBindings(
        InteractionSavedData.get(server).getAllEntries(),
        binding -> loadedEntityPosition(server, binding));
  }

  static List<ContentIssue> validateBindings(
      Collection<InteractionEntry> bindings,
      Function<InteractionEntry, Optional<BlockPos>> entityPosition) {
    List<ContentIssue> issues = new ArrayList<>();
    for (InteractionEntry binding : bindings) {
      int index = 0;
      for (ActionDataEntry action : binding.actionDataSet().entries()) {
        String fieldPath = "actions[" + index++ + "]";
        missingReference(action)
            .ifPresent(
                missing ->
                    issues.add(
                        ContentIssue.of(
                            missing.code(),
                            ContentType.INTERACTION,
                            WAND_BINDING_ID,
                            describe(binding, entityPosition),
                            fieldPath,
                            missing.details())));
      }
    }
    return issues;
  }

  private static Optional<MissingReference> missingReference(ActionDataEntry action) {
    return switch (action.type()) {
      case OPEN_DIALOG ->
          missingContent(
              IssueCode.UNKNOWN_DIALOG_REFERENCE,
              "dialog",
              action.dialogId(),
              DialogContentRegistry::get);
      case OPEN_INTERACTIVE_STORY ->
          missingContent(
              IssueCode.UNKNOWN_STORY_REFERENCE,
              "story",
              action.storyId(),
              InteractiveStoryContentRegistry::get);
      case START_QUEST, COMPLETE_QUEST, FAIL_QUEST -> missingQuest(action);
      case ADVANCE_QUEST_STEP -> missingQuest(action).or(() -> missingStep(action));
      default -> Optional.empty();
    };
  }

  private static Optional<MissingReference> missingQuest(ActionDataEntry action) {
    return missingContent(
        IssueCode.UNKNOWN_QUEST_REFERENCE, "quest", action.questId(), QuestContentRegistry::get);
  }

  private static Optional<MissingReference> missingStep(ActionDataEntry action) {
    return QuestContentRegistry.get(action.questId())
        .filter(quest -> !quest.logic().steps().containsKey(action.stepId()))
        .map(
            quest ->
                new MissingReference(
                    IssueCode.UNKNOWN_QUEST_STEP_REFERENCE,
                    Map.of("quest", quest.id().toString(), "step", action.stepId())));
  }

  private static <T> Optional<MissingReference> missingContent(
      IssueCode code,
      String reference,
      ResourceLocation id,
      Function<ResourceLocation, Optional<T>> registry) {
    return Optional.ofNullable(id).flatMap(registry).isPresent()
        ? Optional.empty()
        : Optional.of(new MissingReference(code, Map.of(reference, String.valueOf(id))));
  }

  private static String describe(
      InteractionEntry binding, Function<InteractionEntry, Optional<BlockPos>> entityPosition) {
    String position =
        Optional.ofNullable(binding.blockPos())
            .or(() -> entityPosition.apply(binding))
            .map(BlockPos::toShortString)
            .orElseGet(() -> "unloaded position, UUID " + binding.targetId());
    String label = binding.label().isBlank() ? "" : " '" + binding.label() + "'";
    return binding.targetKind().name().toLowerCase(Locale.ROOT)
        + label
        + " at "
        + position
        + " in "
        + binding.dimension()
        + " ("
        + binding.eventType().resourceLocation().getPath()
        + ")";
  }

  private static Optional<BlockPos> loadedEntityPosition(
      MinecraftServer server, InteractionEntry binding) {
    ServerLevel level =
        server.getLevel(ResourceKey.create(Registries.DIMENSION, binding.dimension()));
    return Optional.ofNullable(level)
        .map(loadedLevel -> loadedLevel.getEntity(binding.targetId()))
        .map(Entity::blockPosition);
  }

  private record MissingReference(IssueCode code, Map<String, String> details) {}
}
