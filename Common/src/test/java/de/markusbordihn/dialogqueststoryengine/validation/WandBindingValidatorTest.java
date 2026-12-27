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

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestTestFixtures;
import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.TargetKind;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WandBindingValidatorTest {

  private static final ResourceLocation OVERWORLD = new ResourceLocation("minecraft", "overworld");
  private static final ResourceLocation KNOWN_QUEST = new ResourceLocation("test", "known");
  private static final ResourceLocation MISSING = new ResourceLocation("test", "missing");
  private static final UUID TARGET_ID = new UUID(1, 2);

  @BeforeEach
  void installQuest() {
    QuestTestFixtures.install(KNOWN_QUEST);
  }

  @AfterEach
  void clearQuests() {
    QuestTestFixtures.clear();
  }

  private static InteractionEntry blockBinding(ActionDataEntry... actions) {
    InteractionEntry binding =
        InteractionEntry.forBlockInteract(
            TARGET_ID,
            new BlockPos(10, 64, -3),
            TargetKind.BLOCK,
            InteractionType.RIGHT_CLICK,
            "Old sign",
            OVERWORLD);
    List.of(actions).forEach(binding.actionDataSet()::add);
    return binding;
  }

  private static List<ContentIssue> validate(InteractionEntry binding) {
    return WandBindingValidator.validateBindings(List.of(binding), entry -> Optional.empty());
  }

  @Test
  void everyMissingReferenceIsReportedWithItsAction() {
    List<ContentIssue> issues =
        validate(
            blockBinding(
                ActionDataEntry.openDialog(MISSING),
                ActionDataEntry.startQuest(KNOWN_QUEST),
                ActionDataEntry.completeQuest(MISSING),
                ActionDataEntry.advanceQuestStep(KNOWN_QUEST, "missing_step"),
                ActionDataEntry.openInteractiveStory(MISSING),
                ActionDataEntry.sendMessage("hello", "")));

    assertEquals(
        List.of(
            IssueCode.UNKNOWN_DIALOG_REFERENCE,
            IssueCode.UNKNOWN_QUEST_REFERENCE,
            IssueCode.UNKNOWN_QUEST_STEP_REFERENCE,
            IssueCode.UNKNOWN_STORY_REFERENCE),
        issues.stream().map(ContentIssue::code).toList());
    assertEquals(
        List.of("actions[0]", "actions[2]", "actions[3]", "actions[4]"),
        issues.stream().map(ContentIssue::field).toList());
  }

  @Test
  void blockBindingNamesItsPosition() {
    assertEquals(
        "block 'Old sign' at 10, 64, -3 in minecraft:overworld (on_block_interact)",
        validate(blockBinding(ActionDataEntry.openDialog(MISSING))).get(0).file());
  }

  @Test
  void entityBindingNamesItsPositionOrItsUuid() {
    InteractionEntry binding =
        InteractionEntry.forEntityInteract(TARGET_ID, InteractionType.RIGHT_CLICK, "", OVERWORLD);
    binding.actionDataSet().add(ActionDataEntry.openDialog(MISSING));

    assertEquals(
        "entity at 1, 2, 3 in minecraft:overworld (on_entity_interact)",
        WandBindingValidator.validateBindings(
                List.of(binding), entry -> Optional.of(new BlockPos(1, 2, 3)))
            .get(0)
            .file());
    assertEquals(
        "entity at unloaded position, UUID "
            + TARGET_ID
            + " in minecraft:overworld (on_entity_interact)",
        validate(binding).get(0).file());
  }
}
