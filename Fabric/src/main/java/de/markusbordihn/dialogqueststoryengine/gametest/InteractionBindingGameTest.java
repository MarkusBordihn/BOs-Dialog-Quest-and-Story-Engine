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
public class InteractionBindingGameTest {

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testBindAndUnbindBlock(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testBindAndUnbindBlock(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testBindAndUnbindEntity(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testBindAndUnbindEntity(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testStepOnFiresOncePerStep(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testStepOnFiresOncePerStep(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testCancelDefaultIsReported(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testCancelDefaultIsReported(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testBindingsSurviveSaveAndLoad(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testBindingsSurviveSaveAndLoad(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testEditorPacketsNeedPermission(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testEditorPacketsNeedPermission(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testUsedTypesAreNeverOverwritten(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testUsedTypesAreNeverOverwritten(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testWandInTheAirOpensTheMenu(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testWandInTheAirOpensTheMenu(helper);
    helper.succeed();
  }

  @GameTest(template = "dialog_quest_and_story_engine:gametest.3x3x3")
  public void testEditorPacketsAreRateLimited(GameTestHelper helper) {
    InteractionBindingGameTestHelper.testEditorPacketsAreRateLimited(helper);
    helper.succeed();
  }
}
