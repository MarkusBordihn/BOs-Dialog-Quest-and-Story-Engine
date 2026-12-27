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

package de.markusbordihn.dialogqueststoryengine.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@SuppressWarnings("unused")
public class WandActionGameTest {

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testQuestActions(GameTestHelper helper) {
    WandActionGameTestHelper.testQuestActions(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testStoryAndFactActions(GameTestHelper helper) {
    WandActionGameTestHelper.testStoryAndFactActions(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testOpenActions(GameTestHelper helper) {
    WandActionGameTestHelper.testOpenActions(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testMissingContentIsReported(GameTestHelper helper) {
    WandActionGameTestHelper.testMissingContentIsReported(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testGiveActions(GameTestHelper helper) {
    WandActionGameTestHelper.testGiveActions(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testMessageSpeaker(GameTestHelper helper) {
    WandActionGameTestHelper.testMessageSpeaker(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testHighestPriorityRunsFirst(GameTestHelper helper) {
    WandActionGameTestHelper.testHighestPriorityRunsFirst(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testConditionsGateActions(GameTestHelper helper) {
    WandActionGameTestHelper.testConditionsGateActions(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testCommandActionsFollowSecurityConfig(GameTestHelper helper) {
    WandActionGameTestHelper.testCommandActionsFollowSecurityConfig(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testDataPackCommandActionFollowsSecurityConfig(GameTestHelper helper) {
    WandActionGameTestHelper.testDataPackCommandActionFollowsSecurityConfig(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testFunctionActionFollowsSecurityConfig(GameTestHelper helper) {
    WandActionGameTestHelper.testFunctionActionFollowsSecurityConfig(helper);
    helper.succeed();
  }
}
