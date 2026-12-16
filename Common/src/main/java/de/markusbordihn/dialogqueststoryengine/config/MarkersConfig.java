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

public final class MarkersConfig extends Config {

  private static final String CONFIG_FILE = "dialog_quest_and_story_engine-markers.properties";
  private static final String CONFIG_HEADER =
      """
      Dialog, Quest and Story Engine - Markers Configuration

      enable_markers: When true, world markers (item holograms above blocks and entities) are
        synced to players and rendered. (default: true)
      auto_quest_markers: When true, quest givers with interact_entity steps automatically get an
        exclamation mark marker while the quest is available and a question mark marker while it
        is active. (default: true)
      marker_sync_distance: Distance in blocks up to which block markers are sent to a player,
        rounded up to whole chunks. Raise it when players use a larger marker_render_distance.
        (default: 64)
      """;
  private static final String KEY_ENABLE_MARKERS = "enable_markers";
  private static final String KEY_AUTO_QUEST_MARKERS = "auto_quest_markers";
  private static final String KEY_MARKER_SYNC_DISTANCE = "marker_sync_distance";
  private static final boolean DEFAULT_ENABLE_MARKERS = true;
  private static final boolean DEFAULT_AUTO_QUEST_MARKERS = true;
  private static final int DEFAULT_MARKER_SYNC_DISTANCE = 64;
  private static final int MINIMUM_MARKER_SYNC_DISTANCE = 16;
  private static final int MAXIMUM_MARKER_SYNC_DISTANCE = 512;
  private static final int BLOCKS_PER_CHUNK = 16;

  private static volatile boolean markersEnabled = DEFAULT_ENABLE_MARKERS;
  private static volatile boolean autoQuestMarkers = DEFAULT_AUTO_QUEST_MARKERS;
  private static volatile int markerSyncDistance = DEFAULT_MARKER_SYNC_DISTANCE;

  private MarkersConfig() {}

  public static void load(Path configDirectory) {
    Path configFile = configDirectory.resolve(CONFIG_FILE);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    configure(
        parseConfigValue(properties, KEY_ENABLE_MARKERS, DEFAULT_ENABLE_MARKERS),
        parseConfigValue(properties, KEY_AUTO_QUEST_MARKERS, DEFAULT_AUTO_QUEST_MARKERS),
        parseConfigValue(properties, KEY_MARKER_SYNC_DISTANCE, DEFAULT_MARKER_SYNC_DISTANCE));

    updateConfigFileIfChanged(configFile, CONFIG_HEADER, properties, unmodifiedProperties);
  }

  public static void configure(
      boolean markersEnabled, boolean autoQuestMarkers, int markerSyncDistance) {
    MarkersConfig.markersEnabled = markersEnabled;
    MarkersConfig.autoQuestMarkers = autoQuestMarkers;
    MarkersConfig.markerSyncDistance =
        Math.max(
            MINIMUM_MARKER_SYNC_DISTANCE,
            Math.min(markerSyncDistance, MAXIMUM_MARKER_SYNC_DISTANCE));
  }

  public static boolean isMarkersEnabled() {
    return markersEnabled;
  }

  public static boolean isAutoQuestMarkers() {
    return autoQuestMarkers;
  }

  public static int getMarkerSyncChunkRadius() {
    return (markerSyncDistance + BLOCKS_PER_CHUNK - 1) / BLOCKS_PER_CHUNK;
  }
}
