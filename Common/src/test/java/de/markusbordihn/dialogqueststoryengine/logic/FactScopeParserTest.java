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

package de.markusbordihn.dialogqueststoryengine.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.RemoveFactAction;
import de.markusbordihn.dialogqueststoryengine.logic.action.types.SetFactAction;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactCompareCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactEqualsCondition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.types.FactExistsCondition;
import de.markusbordihn.dialogqueststoryengine.registry.ActionHandler;
import de.markusbordihn.dialogqueststoryengine.registry.ConditionHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("Fact scopes without storage are reported as not supported")
class FactScopeParserTest {

  private static final ResourceLocation ID = new ResourceLocation("test", "content");

  private static JsonObject json(FactScope scope) {
    JsonObject json = new JsonObject();
    json.addProperty("scope", scope.name().toLowerCase(Locale.ROOT));
    json.addProperty("fact", "test.key");
    json.addProperty("operator", "equals");
    json.addProperty("value", 1);
    return json;
  }

  @ParameterizedTest
  @EnumSource(FactScope.class)
  void onlyPlayerFactsAreAccepted(FactScope scope) {
    boolean supported = scope == FactScope.PLAYER;
    for (ConditionHandler handler :
        List.<ConditionHandler>of(
            FactEqualsCondition::parse, FactExistsCondition::parse, FactCompareCondition::parse)) {
      List<ContentIssue> issues = new ArrayList<>();
      Condition condition =
          handler.parse(json(scope), ContentType.DIALOG, ID, "content.json", issues);
      assertEquals(!supported, condition == Condition.NEVER);
      assertReported(supported, issues);
    }

    for (ActionHandler handler :
        List.<ActionHandler>of(SetFactAction::parse, RemoveFactAction::parse)) {
      List<ContentIssue> issues = new ArrayList<>();
      Action action = handler.parse(json(scope), ContentType.DIALOG, ID, "content.json", issues);
      if (supported) {
        assertNotEquals(Action.NOOP, action);
      } else {
        assertEquals(Action.NOOP, action);
      }
      assertReported(supported, issues);
    }
  }

  private static void assertReported(boolean supported, List<ContentIssue> issues) {
    if (supported) {
      assertTrue(issues.isEmpty());
      return;
    }

    assertEquals(
        List.of(IssueCode.UNSUPPORTED_FACT_SCOPE), issues.stream().map(ContentIssue::code).toList());
  }
}
