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

package de.markusbordihn.dialogqueststoryengine.client.screen.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.ActionType;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ConditionEditorPanelTest {

  private static final String FACT_CONDITION =
      ConditionEditorSpecs.get(ConditionEditorSpecs.Kind.FACT_EQUALS)
          .build()
          .apply("dqse:met_guard", "true");
  private static final String NESTED_CONDITION =
      "{\"type\":\"dqse:any\",\"conditions\":[" + FACT_CONDITION + "]}";

  private static String reload(String conditionJson) {
    ConditionEditorPanel panel = new ConditionEditorPanel(null, () -> {});
    panel.load(conditionJson);
    return panel.conditionJson();
  }

  @Test
  void supportedConditionSurvivesEditing() {
    assertEquals(FACT_CONDITION, reload(FACT_CONDITION));
  }

  @Test
  void conditionTheEditorCannotDisplayIsKeptUnchanged() {
    assertEquals(NESTED_CONDITION, reload(NESTED_CONDITION));
  }

  @Test
  void customConditionComesBackAfterTryingAnotherType() {
    ConditionEditorPanel panel = new ConditionEditorPanel(null, () -> {});
    panel.load(NESTED_CONDITION);

    panel.selectKind(ConditionEditorSpecs.Kind.FACT_EXISTS);
    assertTrue(panel.isIncomplete());
    panel.selectKind(ConditionEditorSpecs.Kind.CUSTOM);

    assertFalse(panel.isIncomplete());
    assertEquals(NESTED_CONDITION, panel.conditionJson());
  }

  @Test
  void selectedTypeWithoutValuesIsIncomplete() {
    ConditionEditorPanel panel = new ConditionEditorPanel(null, () -> {});
    panel.load("");
    assertFalse(panel.isIncomplete());

    panel.selectKind(ConditionEditorSpecs.Kind.FACT_EQUALS);

    assertTrue(panel.isIncomplete());
  }

  @Test
  void summaryNamesConditionsTheEditorCannotDisplay() {
    ActionDataEntry action =
        ActionDataEntry.giveExperience(7).withConditionAndPriority(NESTED_CONDITION, 0);

    assertEquals("Give Experience: 7 xp  [if custom]", ActionSummary.describe(action));
  }

  @Test
  void summaryNamesActionPriorityAndCondition() {
    ActionDataEntry action =
        ActionDataEntry.startQuest(new ResourceLocation("dqse", "first_quest"))
            .withConditionAndPriority(FACT_CONDITION, 5);

    assertEquals("Advance Quest Step", ActionSummary.typeName(ActionType.ADVANCE_QUEST_STEP));
    assertEquals(
        "Start Quest: dqse:first_quest  [P5]  [if dqse:met_guard = true]",
        ActionSummary.describe(action));
  }
}
