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

package de.markusbordihn.dialogqueststoryengine.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.gametest.DialogRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionList;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import de.markusbordihn.dialogqueststoryengine.logic.condition.GroupOperator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.AdvancementCondition;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ServerAdvancementManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AdvancementReferenceValidatorTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "guide");
  private static final ResourceLocation UNKNOWN_ADVANCEMENT_ID =
      new ResourceLocation("test", "unknown");

  @AfterEach
  void clearRegistry() {
    DialogContentRegistry.clear();
  }

  @Test
  void conditionWithUnknownAdvancementIsReported() {
    DialogChoiceDefinition choice =
        new DialogChoiceDefinition(
            "enter",
            "label",
            new ConditionGroup(
                GroupOperator.ALL,
                List.of(new AdvancementCondition(UNKNOWN_ADVANCEMENT_ID, true))),
            ActionList.EMPTY,
            Optional.empty());
    DialogNodeDefinition node =
        new DialogNodeDefinition("start", "npc", "text", List.of(choice));
    DialogRegistryTestSupport.install(
        Map.of(DIALOG_ID, new DialogDefinition(DIALOG_ID, 1, "start", Map.of("start", node))));

    List<ContentIssue> issues =
        AdvancementReferenceValidator.validate(new ServerAdvancementManager(null));

    assertEquals(1, issues.size());
    assertEquals(IssueCode.UNKNOWN_ADVANCEMENT_REFERENCE, issues.get(0).code());
    assertEquals(DIALOG_ID, issues.get(0).id());
  }
}
