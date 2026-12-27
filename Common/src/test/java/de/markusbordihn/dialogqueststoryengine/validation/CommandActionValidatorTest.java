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
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestTestFixtures;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Command actions blocked by the config are reported")
class CommandActionValidatorTest {

  private static final ResourceLocation QUEST_ID = new ResourceLocation("test", "commands");

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  @BeforeEach
  void installQuestWithCommands() {
    String quest =
        """
        {"schema": 1, "display": {"title_key": "t", "description_key": "d"},
          "logic": {"steps": {"a": {"type": "dqse:manual"}}},
          "on_complete": [{"command": "/say hi"}, {"function": "test:done"}]}
        """;
    QuestTestFixtures.installDefinitions(
        Map.of(
            QUEST_ID,
            QuestContentParser.parse(
                    QUEST_ID, "commands.json", JsonParser.parseString(quest).getAsJsonObject())
                .value()
                .orElseThrow()));
  }

  @AfterEach
  void restoreDefaults() {
    QuestTestFixtures.clear();
    SecurityConfig.configure(false, List.of(), 2);
  }

  private static List<String> blockingConfigKeys() {
    List<ContentIssue> issues = new CommandActionValidator().validate();
    assertTrue(
        issues.stream()
            .allMatch(
                issue ->
                    issue.code() == IssueCode.COMMAND_ACTION_DISABLED
                        && issue.severity() == IssueSeverity.WARNING
                        && issue.field().equals("on_complete")));
    return issues.stream().map(issue -> issue.details().get("config")).toList();
  }

  @Test
  void disabledCommandActionsAreReported() {
    SecurityConfig.configure(false, List.of("*"), 2);

    assertEquals(List.of("enable_command_actions", "enable_command_actions"), blockingConfigKeys());
  }

  @Test
  void commandsOutsideTheWhitelistAreReported() {
    SecurityConfig.configure(true, List.of("give"), 2);

    assertEquals(List.of("command_action_whitelist"), blockingConfigKeys());
  }

  @Test
  void allowedCommandsAreNotReported() {
    SecurityConfig.configure(true, List.of("say"), 2);

    assertEquals(List.of(), blockingConfigKeys());
  }
}
