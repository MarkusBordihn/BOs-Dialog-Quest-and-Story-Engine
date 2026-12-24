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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogSizing;
import de.markusbordihn.dialogqueststoryengine.data.dialog.UnavailableChoiceMode;
import de.markusbordihn.dialogqueststoryengine.data.json.EnumKeys;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class DialogConfig extends Config {

  private static final String CONFIG_FILE = "dialog_quest_and_story_engine-dialog.properties";
  private static final String CONFIG_HEADER =
      """
      Dialog, Quest and Story Engine - Dialog Configuration

      unavailable_choices: How dialog choices with unmet conditions are shown when neither the
        choice nor the dialog decides it. "hide" leaves them out, "lock" shows them disabled.
        (default: hide)
      dialog_size: Size of dialogs that do not define their own size. "dynamic" grows with the text
        and the choices, "fixed" keeps the size of the theme and scrolls longer content.
        (default: dynamic)
      """;
  private static final String KEY_UNAVAILABLE_CHOICES = "unavailable_choices";
  private static final String KEY_DIALOG_SIZE = "dialog_size";
  private static final UnavailableChoiceMode DEFAULT_UNAVAILABLE_CHOICES =
      UnavailableChoiceMode.HIDE;
  private static final DialogSizing DEFAULT_DIALOG_SIZING = DialogSizing.DYNAMIC;

  private static volatile UnavailableChoiceMode unavailableChoices = DEFAULT_UNAVAILABLE_CHOICES;
  private static volatile DialogSizing dialogSizing = DEFAULT_DIALOG_SIZING;

  private DialogConfig() {}

  public static void load(Path configDirectory) {
    Path configFile = configDirectory.resolve(CONFIG_FILE);
    Properties properties = readConfigFile(configFile);
    Properties unmodifiedProperties = (Properties) properties.clone();

    configure(parseEnum(properties, KEY_UNAVAILABLE_CHOICES, DEFAULT_UNAVAILABLE_CHOICES));
    dialogSizing = parseEnum(properties, KEY_DIALOG_SIZE, DEFAULT_DIALOG_SIZING);

    updateConfigFileIfChanged(configFile, CONFIG_HEADER, properties, unmodifiedProperties);
  }

  private static <E extends Enum<E>> E parseEnum(
      Properties properties, String key, E defaultValue) {
    properties.putIfAbsent(key, defaultValue.name().toLowerCase(Locale.ROOT));
    String configuredValue = properties.getProperty(key).trim();
    return EnumKeys.byName(defaultValue.getDeclaringClass(), configuredValue)
        .orElseGet(
            () -> {
              log.error(
                  "{} Unknown value '{}' for key {}, using default.",
                  Constants.LOG_PREFIX,
                  configuredValue,
                  key);
              return defaultValue;
            });
  }

  public static void configure(UnavailableChoiceMode unavailableChoices) {
    DialogConfig.unavailableChoices = unavailableChoices;
  }

  public static UnavailableChoiceMode getUnavailableChoices() {
    return unavailableChoices;
  }

  public static DialogSizing getDialogSizing() {
    return dialogSizing;
  }
}
