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

public final class PersistenceConfig extends Config {

  private static final String CONFIG_FILE = "dialog_quest_and_story_engine-persistence.properties";
  private static final String CONFIG_HEADER =
      """
      Dialog, Quest and Story Engine - Persistence Configuration

      Quest, dialog and story progress is stored in <world>/dqse_playerdata/<player uuid>.dat.

      save_interval_seconds: Seconds between two saves of changed player progress. Progress is
        always saved on logout and server stop. 0 turns the periodic save off. (default: 300)
      """;
  private static final String KEY_SAVE_INTERVAL_SECONDS = "save_interval_seconds";
  private static final int DEFAULT_SAVE_INTERVAL_SECONDS = 300;
  private static final int MAXIMUM_SAVE_INTERVAL_SECONDS = 86400;

  private static volatile int saveIntervalSeconds = DEFAULT_SAVE_INTERVAL_SECONDS;

  private PersistenceConfig() {}

  public static void load(Path configDirectory) {
    Path configFile = configDirectory.resolve(CONFIG_FILE);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    configure(
        parseConfigValue(properties, KEY_SAVE_INTERVAL_SECONDS, DEFAULT_SAVE_INTERVAL_SECONDS));

    updateConfigFileIfChanged(configFile, CONFIG_HEADER, properties, unmodifiedProperties);
  }

  public static void configure(int saveIntervalSeconds) {
    PersistenceConfig.saveIntervalSeconds =
        Math.max(0, Math.min(saveIntervalSeconds, MAXIMUM_SAVE_INTERVAL_SECONDS));
  }

  public static int getSaveIntervalSeconds() {
    return saveIntervalSeconds;
  }
}
