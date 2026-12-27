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

package de.markusbordihn.dialogqueststoryengine.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentParser;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class LocalIdCheckTest {

  private static final ResourceLocation ID = new ResourceLocation("test", "content");
  private static final String FILE = "content.json";

  private static ParseResult<?> dialog(String nodeId, String firstChoice, String secondChoice) {
    String json =
        "{\"schema\": 1, \"start_node\": \"%s\", \"nodes\": {\"%s\": {\"speaker_key\": \"s\","
            + " \"text_key\": \"t\", \"choices\": %s}}}";
    return DialogContentParser.parse(
        ID,
        FILE,
        JsonParser.parseString(
                json.formatted(nodeId, nodeId, choices(firstChoice, secondChoice)))
            .getAsJsonObject());
  }

  private static String choices(String firstChoice, String secondChoice) {
    return "[{\"id\": \"%s\", \"label_key\": \"a\"}, {\"id\": \"%s\", \"label_key\": \"b\"}]"
        .formatted(firstChoice, secondChoice);
  }

  private static void assertIssue(ParseResult<?> result, IssueCode code, String field) {
    assertEquals(
        List.of(field),
        result.issues().stream()
            .filter(issue -> issue.code() == code)
            .map(issue -> issue.field())
            .toList());
  }

  @Test
  void duplicateChoiceIdsAreReported() {
    assertIssue(dialog("start", "yes", "yes"), IssueCode.DUPLICATE_ID, "nodes.start.choices");
    assertIssue(
        InteractiveStoryContentParser.parse(
            ID,
            FILE,
            JsonParser.parseString(
                    "{\"schema\": 1, \"display_story_id\": \"test:entry\", \"choices\": "
                        + choices("go", "go")
                        + "}")
                .getAsJsonObject()),
        IssueCode.DUPLICATE_ID,
        "choices");
    assertTrue(dialog("start", "yes", "no").issues().isEmpty());
  }

  @Test
  void invalidNodeAndChoiceIdsAreReportedAndStayUsable() {
    ParseResult<?> node = dialog("Start Node", "yes", "no");
    ParseResult<?> choice = dialog("start", "yes", "Say No");

    assertIssue(node, IssueCode.INVALID_ID, "nodes.Start Node");
    assertIssue(choice, IssueCode.INVALID_ID, "nodes.start.choices[1].id");
    assertTrue(node.isSuccess() && choice.isSuccess());
  }

  @Test
  void invalidStepIdRejectsTheQuest() {
    ParseResult<?> result =
        QuestContentParser.parse(
            ID,
            FILE,
            JsonParser.parseString(
                    "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\":"
                        + " \"d\"}, \"logic\": {\"steps\": {\"Talk To Bob\": {\"type\":"
                        + " \"dqse:manual\"}}}}")
                .getAsJsonObject());

    assertIssue(result, IssueCode.INVALID_ID, "steps.Talk To Bob");
    assertFalse(result.isSuccess());
  }
}
