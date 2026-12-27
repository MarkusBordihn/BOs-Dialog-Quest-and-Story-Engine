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

import de.markusbordihn.dialogqueststoryengine.Constants;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@SuppressWarnings("unused")
@PrefixGameTestTemplate(value = false)
@GameTestHolder(Constants.MOD_ID)
public class PlayerSyncGameTest {

  @GameTest(template = "gametest.3x3x3")
  public void progressSurvivesRelog(GameTestHelper helper) {
    PlayerSyncGameTestHelper.progressSurvivesRelog(helper);
    helper.succeed();
  }

  @GameTest(template = "gametest.3x3x3")
  public void blockMarkersFollowThePlayer(GameTestHelper helper) {
    PlayerSyncGameTestHelper.blockMarkersFollowThePlayer(helper);
    helper.succeed();
  }

  @GameTest(template = "gametest.3x3x3")
  public void markersFollowTimeWeatherAndLevel(GameTestHelper helper) {
    PlayerSyncGameTestHelper.markersFollowTimeWeatherAndLevel(helper);
    helper.succeed();
  }

  @GameTest(template = "gametest.3x3x3")
  public void traceIsClearedOnLogout(GameTestHelper helper) {
    PlayerSyncGameTestHelper.traceIsClearedOnLogout(helper);
    helper.succeed();
  }

  @GameTest(template = "gametest.3x3x3")
  public void editorReceivesServerContent(GameTestHelper helper) {
    PlayerSyncGameTestHelper.editorReceivesServerContent(helper);
    helper.succeed();
  }
}
