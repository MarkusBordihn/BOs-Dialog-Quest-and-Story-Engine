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

package de.markusbordihn.dialogqueststoryengine.logic.action.types;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class DisplayTitleActionTest {

  private static final ResourceLocation CONTENT_ID = new ResourceLocation("test", "display_title");

  private static Action parse(String json, List<ContentIssue> issues) {
    JsonObject jsonObject = JsonParser.parseString(json).getAsJsonObject();
    return DisplayTitleAction.parse(
        jsonObject, ContentType.INTERACTION, CONTENT_ID, "test.json", issues);
  }

  @Test
  void parseAcceptsLiteralTitleWithDefaults() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"title\": \"Chapter One\"}", issues);

    assertTrue(issues.isEmpty());
    DisplayTitleAction displayTitleAction = assertInstanceOf(DisplayTitleAction.class, action);
    assertTrue(displayTitleAction.title().literal());
    assertEquals("Chapter One", displayTitleAction.title().value());
    assertEquals(Optional.empty(), displayTitleAction.subtitle());
    assertEquals(DisplayTitleAction.DisplayTitleMode.TITLE, displayTitleAction.mode());
    assertEquals(10, displayTitleAction.fadeInTicks());
    assertEquals(70, displayTitleAction.stayTicks());
    assertEquals(20, displayTitleAction.fadeOutTicks());
  }

  @Test
  void parseAcceptsTranslationKeysAndTimes() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action =
        parse(
            """
            {
              "title_key": "dqse_example.title.chapter_one",
              "subtitle_key": "dqse_example.title.chapter_one_sub",
              "times": { "fade_in": 5, "stay": 80, "fade_out": 15 }
            }
            """,
            issues);

    assertTrue(issues.isEmpty());
    DisplayTitleAction displayTitleAction = assertInstanceOf(DisplayTitleAction.class, action);
    assertEquals("dqse_example.title.chapter_one", displayTitleAction.title().value());
    assertTrue(displayTitleAction.subtitle().isPresent());
    assertEquals(5, displayTitleAction.fadeInTicks());
    assertEquals(80, displayTitleAction.stayTicks());
    assertEquals(15, displayTitleAction.fadeOutTicks());
  }

  @Test
  void parseAcceptsActionbarMode() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"title\": \"Quest updated!\", \"mode\": \"actionbar\"}", issues);

    DisplayTitleAction displayTitleAction = assertInstanceOf(DisplayTitleAction.class, action);
    assertEquals(DisplayTitleAction.DisplayTitleMode.ACTIONBAR, displayTitleAction.mode());
  }

  @Test
  void parseReportsConflictForTitleAndTitleKey() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"title\": \"A\", \"title_key\": \"b.c\"}", issues);

    assertEquals(Action.NOOP, action);
    assertTrue(
        issues.stream().anyMatch(issue -> issue.code() == IssueCode.LOCALIZED_TEXT_CONFLICT));
  }

  @Test
  void parseReportsMissingTitle() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"mode\": \"title\"}", issues);

    assertEquals(Action.NOOP, action);
    assertTrue(issues.stream().anyMatch(issue -> issue.code() == IssueCode.MISSING_FIELD));
  }

  @Test
  void parseReportsUnknownMode() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"title\": \"A\", \"mode\": \"popup\"}", issues);

    assertEquals(Action.NOOP, action);
    assertTrue(issues.stream().anyMatch(issue -> issue.code() == IssueCode.INVALID_FIELD_TYPE));
  }

  @Test
  void executeWithoutPlayerDoesNotThrow() {
    List<ContentIssue> issues = new ArrayList<>();
    Action action = parse("{\"title\": \"Chapter One\"}", issues);
    ActionContext actionContext = ActionContext.ofTest(new PlayerState(UUID.randomUUID()));

    assertDoesNotThrow(() -> action.execute(actionContext));
  }
}
