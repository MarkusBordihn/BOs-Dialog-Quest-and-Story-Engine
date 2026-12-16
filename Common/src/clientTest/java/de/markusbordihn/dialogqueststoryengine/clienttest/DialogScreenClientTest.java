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

package de.markusbordihn.dialogqueststoryengine.clienttest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DialogScreenClientTest extends ClientTestBase {

  private static final String WELCOME_PACKAGE_CHOICE = "[once] Give me my welcome package";
  private static final String LEARN_SECRET_CHOICE = "[fact] Tell me a secret";
  private static final String SECRET_ROOM_CHOICE = "[gated] Ask about the secret room";
  private static final String SECRET_FACT = "dqse_test.secret_known";
  private static final String OBJECT_FACT = "dqse_test.object_known";
  private static final String LEARN_OBJECT_CHOICE = "[object] Learn the object fact";
  private static final String OBJECT_GATED_CHOICE = "[object] Visible through the object form";

  @Test
  @DisplayName("Guide dialog opens by command and its close choice ends the session")
  void closeChoiceEndsTheSession() {
    openGuideDialog();
    client.saveScreenshot("guide_dialog");

    clickDialogChoice("Goodbye");

    client.await(Until.noScreen());
    openGuideDialog();
    client.pressKey("escape");
    client.await(Until.noScreen());
    openGuideDialog();
    client.pressKey("escape");
    client.await(Until.noScreen());
  }

  @Test
  @DisplayName("Fact choice reveals the fact-gated choice on the re-rendered node")
  void factChoiceRevealsGatedChoice() {
    client.runCommandSilently("dqse fact remove " + SECRET_FACT);
    openGuideDialog();
    client.assertState(Until.not(Until.widgetPresent(By.text(SECRET_ROOM_CHOICE))));

    clickDialogChoice(LEARN_SECRET_CHOICE);

    client.await(Until.widgetPresent(By.text(SECRET_ROOM_CHOICE)));
    client.saveScreenshot("gated_choice_visible");
    clickDialogChoice(SECRET_ROOM_CHOICE);
    client.await(Until.widgetPresent(By.text("Back")));
    clickDialogChoice("Back");
    client.await(Until.widgetPresent(By.text(SECRET_ROOM_CHOICE)));
    String factFeedback = runModCommand("dqse fact get " + SECRET_FACT).feedback();
    assertTrue(factFeedback.contains("true"), factFeedback);
  }

  @Test
  @DisplayName("Once choice delivers its item and chat message and disappears afterwards")
  void onceChoiceDeliversRewardOnlyOnce() {
    client.clearInventory();
    openGuideDialog();

    awaitChatLine(
        () -> clickDialogChoice(WELCOME_PACKAGE_CHOICE),
        "You received your one-time welcome package.");

    client.await(
        Until.itemCount("minecraft:emerald", 1),
        Until.widgetPresent(By.text(LEARN_SECRET_CHOICE)),
        Until.not(Until.widgetPresent(By.text(WELCOME_PACKAGE_CHOICE))));
    client.pressKey("escape");
    client.await(Until.noScreen());
    openGuideDialog();
    client.assertState(Until.not(Until.widgetPresent(By.text(WELCOME_PACKAGE_CHOICE))));
  }

  @Test
  @DisplayName("Object-form choice conditions hide the choice without the fact and show it with it")
  void objectFormConditionGatesChoice() {
    client.runCommandSilently("dqse fact remove " + OBJECT_FACT);
    client.runCommand(
        "dqse dialog open dqse_test:object_conditions",
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text(LEARN_OBJECT_CHOICE)));
    client.assertState(Until.not(Until.widgetPresent(By.text(OBJECT_GATED_CHOICE))));

    clickDialogChoice(LEARN_OBJECT_CHOICE);

    client.await(Until.widgetPresent(By.text(OBJECT_GATED_CHOICE)));
    client.saveScreenshot("object_form_choice_visible");
  }

  @AfterEach
  void forgetSecretAndEmptyInventory() {
    client.runCommandSilently("dqse fact remove " + SECRET_FACT);
    client.runCommandSilently("dqse fact remove " + OBJECT_FACT);
    client.clearInventory();
  }
}
