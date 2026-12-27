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
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.content.quest.QuestTestFixtures;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import java.time.Duration;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ValidationServiceTest {

  private static final int QUEST_COUNT = 5000;

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  @BeforeEach
  void clearIssues() {
    ContentIssueTracker.clearAll();
  }

  @AfterEach
  void removeQuestsAndTheirIssues() {
    QuestTestFixtures.clear();
    ValidationService.validate();
    ContentIssueTracker.clearAll();
  }

  @Test
  void repeatedValidationOfManyQuestsIsFastAndReplacesItsIssues() {
    QuestTestFixtures.install(
        IntStream.range(0, QUEST_COUNT)
            .mapToObj(index -> new ResourceLocation("test", "unreachable_" + index))
            .toArray(ResourceLocation[]::new));

    int issueCount = assertTimeout(Duration.ofSeconds(5), ValidationService::validate);
    int repeatedIssueCount = assertTimeout(Duration.ofSeconds(5), ValidationService::validate);

    assertTrue(issueCount >= QUEST_COUNT);
    assertEquals(issueCount, repeatedIssueCount);
    assertEquals(issueCount, ContentIssueTracker.issues().size());
  }
}
