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
public class CommandGameTest {

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testCommandsNeedOperatorLevel(GameTestHelper helper) {
    CommandGameTestHelper.testCommandsNeedOperatorLevel(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testFactCommands(GameTestHelper helper) {
    CommandGameTestHelper.testFactCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testFactSuggestionsOmitInternalFacts(GameTestHelper helper) {
    CommandGameTestHelper.testFactSuggestionsOmitInternalFacts(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testQuestCommands(GameTestHelper helper) {
    CommandGameTestHelper.testQuestCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testQuestResetCommand(GameTestHelper helper) {
    CommandGameTestHelper.testQuestResetCommand(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testMemoryResetCommands(GameTestHelper helper) {
    CommandGameTestHelper.testMemoryResetCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testDialogAndStoryCommands(GameTestHelper helper) {
    CommandGameTestHelper.testDialogAndStoryCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3", batch = "reload")
  public void testReloadReportsIssues(GameTestHelper helper) {
    CommandGameTestHelper.testReloadReportsIssues(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testBlockCommands(GameTestHelper helper) {
    CommandGameTestHelper.testBlockCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testHolopadCommands(GameTestHelper helper) {
    CommandGameTestHelper.testHolopadCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testMarkerCommandsOnBlock(GameTestHelper helper) {
    CommandGameTestHelper.testMarkerCommandsOnBlock(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testMarkerCommandOnEntity(GameTestHelper helper) {
    CommandGameTestHelper.testMarkerCommandOnEntity(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testListClearAndOverviewCommands(GameTestHelper helper) {
    CommandGameTestHelper.testListClearAndOverviewCommands(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testBundledContentValidates(GameTestHelper helper) {
    CommandGameTestHelper.testBundledContentValidates(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testUnknownTargetPlayerFails(GameTestHelper helper) {
    CommandGameTestHelper.testUnknownTargetPlayerFails(helper);
    helper.succeed();
  }
}
