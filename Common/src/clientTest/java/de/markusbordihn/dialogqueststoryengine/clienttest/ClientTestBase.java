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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.EventRecorder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientBuilder;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClientExtension;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.CompareOptions;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.Parameters;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.TestArea;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.CaptureComparison;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.ControlCommandRunResult;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.GuiBounds;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.api.Window;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.data.transport.RuntimeEvent;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.RegisterExtension;

abstract class ClientTestBase {

  @RegisterExtension
  static final GameClientExtension client =
      GameClientExtension.shared(ClientTestBase::configureLaunch);

  static final String DIALOG_SCREEN_CLASS =
      "de.markusbordihn.dialogqueststoryengine.client.screen.dialog.DialogScreen";
  static final String HOLOPAD_SCREEN_CLASS =
      "de.markusbordihn.dialogqueststoryengine.client.holopad.HolopadScreen";
  static final String TEST_MODE_FACT = "dqse_test.enabled";
  static final int PLATFORM_Y = 99;
  static final int STANDING_Y = PLATFORM_Y + 1;
  static final int OUTSIDE_TEST_AREA_X = 40;
  static final long FRAME_SETTLE_TICKS = 10;
  static final CompareOptions RENDER_COMPARE =
      CompareOptions.DEFAULT.withTolerance(24).withMinimumClusterSize(12);

  private static final String SUITE_NAME = "Dialog, Quest and Story Engine";
  private static final String CHAT_EVENT = "chat.message.received";
  private static final Duration CHAT_TIMEOUT = Duration.ofSeconds(15);

  static GameClientBuilder configureLaunch(GameClientBuilder builder) {
    GameClientBuilder configuredBuilder =
        builder
            .withSuiteName(SUITE_NAME)
            .withWindowSize(1280, 720)
            .withGuiScale(2)
            .withAllowedCommands("dqse", "summon", "kill")
            .withRenderSettings(Parameters.of().with("clouds", "off"))
            .withLayoutChecksOnScreenshot();
    return DedicatedTestServer.isTestRun() ? configuredBuilder : configuredBuilder.withWorld();
  }

  static ControlCommandRunResult runModCommand(String command) {
    ControlCommandRunResult result = client.runCommandSilently(command);
    assertTrue(result.result() > 0, "/" + command + " failed: " + result.feedback());
    return result;
  }

  static void enableTestMode() {
    runModCommand("dqse fact set " + TEST_MODE_FACT + " true");
  }

  static void disableTestMode() {
    client.runCommandSilently("dqse fact remove " + TEST_MODE_FACT);
  }

  static void buildPlatform(int centerX, int centerZ) {
    client.fill(
        TestArea.between(
            centerX - 3, PLATFORM_Y, centerZ - 3, centerX + 3, PLATFORM_Y, centerZ + 6),
        "minecraft:smooth_stone");
  }

  static void standOnPlatform(int centerX, int centerZ, float yaw, float pitch) {
    buildPlatform(centerX, centerZ);
    client.teleport(centerX + 0.5, STANDING_Y, centerZ + 0.5, yaw, pitch);
    client.await(Until.chunksRendered());
  }

  static String awaitChatLine(Runnable trigger, String expectedText) {
    try (EventRecorder recorder = client.record()) {
      client.subscribe(CHAT_EVENT);
      try {
        trigger.run();
        return recorder
            .poll(event -> chatText(event).contains(expectedText), CHAT_TIMEOUT)
            .map(ClientTestBase::chatText)
            .orElseThrow(
                () ->
                    new AssertionError(
                        "No chat line containing '"
                            + expectedText
                            + "', received: "
                            + recorder.recorded().stream()
                                .map(ClientTestBase::chatText)
                                .collect(Collectors.joining(" | "))));
      } finally {
        client.unsubscribe(CHAT_EVENT);
      }
    }
  }

  static long countChatLines(Runnable trigger, String expectedText, long settleTicks) {
    try (EventRecorder recorder = client.record()) {
      client.subscribe(CHAT_EVENT);
      try {
        trigger.run();
        client.await(Until.ticksElapsed(settleTicks));
        return recorder.recorded().stream()
            .filter(event -> chatText(event).contains(expectedText))
            .count();
      } finally {
        client.unsubscribe(CHAT_EVENT);
      }
    }
  }

  static void openGuideDialog() {
    client.runCommand(
        "dqse dialog open dqse_test:guide",
        Until.screenInstanceOf(DIALOG_SCREEN_CLASS),
        Until.widgetPresent(By.text("Goodbye")));
  }

  static void clickDialogChoice(String choiceLabel) {
    clickDialogChoice(choiceLabel, ThemeFrame.STANDARD_PANEL);
  }

  static void clickDialogChoice(String choiceLabel, ThemeFrame themeFrame) {
    clickWhereThemedWidgetIsDrawn(By.text(choiceLabel), themeFrame);
  }

  static void clickHolopadButton(By button) {
    clickWhereThemedWidgetIsDrawn(button, ThemeFrame.HOLOPAD);
  }

  static void assertThemedWidgetPosition(By locator, int themeX, int themeWidth) {
    GuiBounds logicalBounds = GuiBounds.from(client.widget(locator).get("bounds"));
    assertEquals(themeX, (int) logicalBounds.x(), logicalBounds::toString);
    assertEquals(themeWidth, (int) logicalBounds.width(), logicalBounds::toString);
  }

  static CaptureComparison changesSince(String baselineFrame) {
    return client.compare(baselineFrame, RENDER_COMPARE).comparison();
  }

  static CaptureComparison awaitChangesSince(
      String baselineFrame, Function<String, CaptureComparison> comparison, long minimumPixels) {
    return client.awaitValue(
        "at least " + minimumPixels + " changed pixels",
        () -> comparison.apply(baselineFrame),
        changes -> changes.changedPixels() >= minimumPixels);
  }

  static CaptureComparison awaitBackToBaseline(
      String baselineFrame, Function<String, CaptureComparison> comparison, long maximumPixels) {
    return client.awaitValue(
        "at most " + maximumPixels + " changed pixels",
        () -> comparison.apply(baselineFrame),
        changes -> changes.changedPixels() <= maximumPixels);
  }

  static CaptureComparison changesInTitleBandSince(String baselineFrame) {
    CaptureComparison fullFrame = changesSince(baselineFrame);
    int height = (int) fullFrame.spaceHeight();
    return client
        .compare(
            baselineFrame,
            RENDER_COMPARE.withRegion(
                0, height * 35 / 100, (int) fullFrame.spaceWidth(), height * 30 / 100))
        .comparison();
  }

  static CaptureComparison changesAboveEntitySince(String baselineFrame) {
    CaptureComparison fullFrame = changesSince(baselineFrame);
    int thirdOfWidth = (int) fullFrame.spaceWidth() / 3;
    return client
        .compare(
            baselineFrame,
            RENDER_COMPARE.withRegion(
                thirdOfWidth, 0, thirdOfWidth, (int) fullFrame.spaceHeight() * 2 / 5))
        .comparison();
  }

  private static void clickWhereThemedWidgetIsDrawn(By locator, ThemeFrame themeFrame) {
    client.await(Until.widgetEnabled(locator));
    GuiBounds logicalBounds = GuiBounds.from(client.widget(locator).get("bounds"));
    clickAtThemePosition(
        logicalBounds.x() + logicalBounds.width() / 2.0,
        logicalBounds.y() + logicalBounds.height() / 2.0,
        themeFrame);
  }

  // ThemedScreen.render draws widgets scaled by ThemeViewport, the toolkit reports unscaled bounds.
  static void clickAtThemePosition(double themeX, double themeY, ThemeFrame themeFrame) {
    Window window = client.api().state().screenGet().window();
    float fit =
        Math.min(
            (float) window.guiWidth() / themeFrame.width,
            (float) window.guiHeight() / themeFrame.height);
    float scale =
        fit >= 1.0f
            ? Math.min(themeFrame.maximumScale, (float) Math.floor(fit))
            : (float) Math.floor(fit * 4.0f) / 4.0f;
    long originX = (window.guiWidth() - Math.round(themeFrame.width * scale)) / 2;
    long freeHeight = window.guiHeight() - Math.round(themeFrame.height * scale);
    long originY = themeFrame.isAtBottom ? freeHeight : freeHeight / 2;
    clickAt(originX + themeX * scale, originY + themeY * scale);
  }

  private static void clickAt(double guiX, double guiY) {
    client
        .input()
        .mouseButton(
            Parameters.of("button", "left")
                .with("action", "click")
                .with("x", guiX)
                .with("y", guiY));
  }

  private static String chatText(RuntimeEvent event) {
    return event.data().optionalString("text").orElse("");
  }

  @AfterEach
  void closeStoryScreenAndLeaveTestMode() {
    if (client.isScreenInstanceOf(DIALOG_SCREEN_CLASS)
        || client.isScreenInstanceOf(HOLOPAD_SCREEN_CLASS)) {
      client.pressKey("escape");
      client.await(Until.noScreen());
    }
    disableTestMode();
  }

  enum ThemeFrame {
    STANDARD_PANEL(295, 216, 1, false),
    BOTTOM_BAR(427, 240, 1, true),
    NOVEL(427, 240, 1, false),
    HOLOPAD(320, 240, 4, false);

    private final int width;
    private final int height;
    private final float maximumScale;
    private final boolean isAtBottom;

    ThemeFrame(int width, int height, float maximumScale, boolean isAtBottom) {
      this.width = width;
      this.height = height;
      this.maximumScale = maximumScale;
      this.isAtBottom = isAtBottom;
    }
  }
}
