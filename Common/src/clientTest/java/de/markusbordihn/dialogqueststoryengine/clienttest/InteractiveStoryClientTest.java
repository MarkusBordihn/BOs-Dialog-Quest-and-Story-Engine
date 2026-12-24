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

package de.markusbordihn.dialogqueststoryengine.clienttest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InteractiveStoryClientTest extends ClientTestBase {

  private static final By ACCEPT_CHOICE = By.text("Accept");
  private static final By SECRET_CHOICE = By.text("[condition] Secret choice");
  private static final String SECRET_FACT = "dqse_test.story_secret";
  private static final String CHOICE_FACT = "dqse_test.story_choice";
  private static final String OPENED_FACT = "dqse_test.story_opened";

  private static void openGuideStory() {
    client.runCommand(
        "dqse story open dqse_test:guide_story",
        Until.screenInstanceOf(HOLOPAD_SCREEN_CLASS),
        Until.widgetPresent(ACCEPT_CHOICE));
  }

  private static void assertFact(String fact, String expectedValue) {
    String feedback = runModCommand("dqse fact get " + fact).feedback();
    assertTrue(feedback.contains(expectedValue), feedback);
  }

  @Test
  @DisplayName("A story choice runs its actions and closes the story")
  void storyChoiceRunsItsActions() {
    openGuideStory();
    client.assertState(Until.not(Until.widgetPresent(SECRET_CHOICE)));
    client.saveScreenshot("interactive_story");

    awaitChatLine(() -> clickHolopadButton(ACCEPT_CHOICE), "Story choice accepted.");

    client.await(Until.noScreen());
    assertFact(OPENED_FACT, "true");
    assertFact(CHOICE_FACT, "accept");
  }

  @Test
  @DisplayName("A conditional story choice appears only with its fact")
  void conditionalStoryChoiceNeedsItsFact() {
    runModCommand("dqse fact set " + SECRET_FACT + " true");
    openGuideStory();

    clickHolopadButton(SECRET_CHOICE);

    client.await(Until.noScreen());
    assertFact(CHOICE_FACT, "secret");
  }

  @AfterEach
  void forgetStoryFacts() {
    client.runCommandSilently("dqse fact remove " + SECRET_FACT);
    client.runCommandSilently("dqse fact remove " + CHOICE_FACT);
    client.runCommandSilently("dqse fact remove " + OPENED_FACT);
  }
}
