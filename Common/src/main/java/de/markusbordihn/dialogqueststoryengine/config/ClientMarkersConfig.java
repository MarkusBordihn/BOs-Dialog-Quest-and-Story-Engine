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

package de.markusbordihn.dialogqueststoryengine.config;

import java.nio.file.Path;
import java.util.Properties;

public final class ClientMarkersConfig extends Config {

  private static final String CONFIG_FILE =
      "dialog_quest_and_story_engine-markers-client.properties";
  private static final String CONFIG_HEADER =
      """
      Dialog, Quest and Story Engine - Client Markers Configuration

      markers_enabled: When true, synced world markers are rendered. (default: true)
      marker_render_distance: Maximum distance in blocks at which markers are rendered.
        (default: 48)
      marker_max_rendered: Maximum number of markers rendered at the same time, nearest first.
        (default: 32)
      marker_default_alpha_percent: Transparency applied to markers that do not define their own
        alpha, in percent from 0 (invisible) to 100 (opaque). (default: 50)
      marker_default_tint: Tint color as #RRGGBB applied to markers that do not define their own
        tint. #FFFFFF keeps the original item colors. (default: #FFFFFF)
      """;
  private static final String KEY_MARKERS_ENABLED = "markers_enabled";
  private static final String KEY_RENDER_DISTANCE = "marker_render_distance";
  private static final String KEY_MAX_RENDERED = "marker_max_rendered";
  private static final String KEY_DEFAULT_ALPHA_PERCENT = "marker_default_alpha_percent";
  private static final String KEY_DEFAULT_TINT = "marker_default_tint";
  private static final boolean DEFAULT_MARKERS_ENABLED = true;
  private static final int DEFAULT_RENDER_DISTANCE = 48;
  private static final int DEFAULT_MAX_RENDERED = 32;
  private static final int DEFAULT_ALPHA_PERCENT = 50;
  private static final String DEFAULT_TINT = "#FFFFFF";

  private static volatile boolean markersEnabled = DEFAULT_MARKERS_ENABLED;
  private static volatile int renderDistance = DEFAULT_RENDER_DISTANCE;
  private static volatile int maxRendered = DEFAULT_MAX_RENDERED;
  private static volatile float defaultAlpha = DEFAULT_ALPHA_PERCENT / 100.0f;
  private static volatile int defaultTint = 0xFFFFFFFF;

  private ClientMarkersConfig() {}

  public static void load(Path configDirectory) {
    Path configFile = configDirectory.resolve(CONFIG_FILE);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    markersEnabled = parseConfigValue(properties, KEY_MARKERS_ENABLED, DEFAULT_MARKERS_ENABLED);
    renderDistance =
        Math.max(8, parseConfigValue(properties, KEY_RENDER_DISTANCE, DEFAULT_RENDER_DISTANCE));
    maxRendered = Math.max(1, parseConfigValue(properties, KEY_MAX_RENDERED, DEFAULT_MAX_RENDERED));
    int alphaPercent =
        Math.min(
            100,
            Math.max(
                0, parseConfigValue(properties, KEY_DEFAULT_ALPHA_PERCENT, DEFAULT_ALPHA_PERCENT)));
    defaultAlpha = alphaPercent / 100.0f;
    defaultTint = parseTint(properties.getProperty(KEY_DEFAULT_TINT, DEFAULT_TINT));
    if (!properties.containsKey(KEY_DEFAULT_TINT)) {
      properties.setProperty(KEY_DEFAULT_TINT, DEFAULT_TINT);
    }

    updateConfigFileIfChanged(configFile, CONFIG_HEADER, properties, unmodifiedProperties);
  }

  private static int parseTint(String tintValue) {
    if (tintValue != null && tintValue.matches("#[0-9a-fA-F]{6}")) {
      return 0xFF000000 | Integer.parseInt(tintValue.substring(1), 16);
    }

    return 0xFFFFFFFF;
  }

  public static boolean isMarkersEnabled() {
    return markersEnabled;
  }

  public static int getRenderDistance() {
    return renderDistance;
  }

  public static int getMaxRendered() {
    return maxRendered;
  }

  public static float getDefaultAlpha() {
    return defaultAlpha;
  }

  public static int getDefaultTint() {
    return defaultTint;
  }
}
