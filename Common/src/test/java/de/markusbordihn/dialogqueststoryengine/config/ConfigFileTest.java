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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogSizing;
import de.markusbordihn.dialogqueststoryengine.data.dialog.UnavailableChoiceMode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("Config files are created, read and corrected")
class ConfigFileTest {

  private static final String FILE_PREFIX = "dialog_quest_and_story_engine-";
  private static final List<Consumer<Path>> LOADERS =
      List.of(
          SecurityConfig::load,
          FeedbackConfig::load,
          ValidationConfig::load,
          MarkersConfig::load,
          PersistenceConfig::load,
          DialogConfig::load,
          ClientMarkersConfig::load);

  @TempDir Path configDirectory;
  @TempDir Path emptyDirectory;

  private static void loadAll(Path directory) {
    LOADERS.forEach(loader -> loader.accept(directory));
  }

  private Path write(String name, String... lines) throws IOException {
    return Files.write(
        this.configDirectory.resolve(FILE_PREFIX + name + ".properties"), List.of(lines));
  }

  @AfterEach
  void restoreDefaults() {
    loadAll(this.emptyDirectory);
  }

  @Test
  void firstStartWritesOneFilePerConfigWithDefaults() throws IOException {
    loadAll(this.configDirectory);

    try (Stream<Path> files = Files.list(this.configDirectory)) {
      assertEquals(LOADERS.size(), files.count());
    }
    assertFalse(SecurityConfig.isCommandActionsEnabled());
    assertEquals(List.of(), SecurityConfig.getCommandActionWhitelist());
    assertEquals(2, SecurityConfig.getDefaultCommandPermissionLevel());
    assertTrue(FeedbackConfig.isQuestChatFeedback());
    assertFalse(FeedbackConfig.isInteractionDebugFeedback());
    assertTrue(ValidationConfig.isStrictRegistryReferences());
    assertTrue(MarkersConfig.isMarkersEnabled());
    assertTrue(MarkersConfig.isAutoQuestMarkers());
    assertEquals(4, MarkersConfig.getMarkerSyncChunkRadius());
    assertEquals(300, PersistenceConfig.getSaveIntervalSeconds());
    assertEquals(UnavailableChoiceMode.HIDE, DialogConfig.getUnavailableChoices());
    assertEquals(DialogSizing.DYNAMIC, DialogConfig.getDialogSizing());
    assertTrue(ClientMarkersConfig.isMarkersEnabled());
    assertEquals(48, ClientMarkersConfig.getRenderDistance());
    assertEquals(32, ClientMarkersConfig.getMaxRendered());
    assertEquals(0.5f, ClientMarkersConfig.getDefaultAlpha());
    assertEquals(0xFFFFFFFF, ClientMarkersConfig.getDefaultTint());
  }

  @Test
  void editedValuesAreUsedAndTheFileStaysUntouched() throws IOException {
    Path security =
        this.write(
            "security",
            "# my own comment",
            "enable_command_actions=true",
            "command_action_whitelist= say, give ,,",
            "default_command_permission_level=3");
    this.write("feedback", "quest_chat_feedback=false", "interaction_debug_feedback=true");
    this.write("validation", "strict_registry_references=false");
    this.write(
        "markers",
        "enable_markers=false",
        "auto_quest_markers=false",
        "marker_sync_distance=100");
    this.write("persistence", "save_interval_seconds=0");
    this.write("dialog", "unavailable_choices=Lock", "dialog_size=fixed");
    this.write(
        "markers-client",
        "markers_enabled=false",
        "marker_render_distance=96",
        "marker_max_rendered=5",
        "marker_default_alpha_percent=80",
        "marker_default_tint=#102030");
    String securityBefore = Files.readString(security);

    loadAll(this.configDirectory);

    assertTrue(SecurityConfig.isCommandActionsEnabled());
    assertEquals(List.of("say", "give"), SecurityConfig.getCommandActionWhitelist());
    assertEquals(3, SecurityConfig.getDefaultCommandPermissionLevel());
    assertEquals(securityBefore, Files.readString(security));
    assertFalse(FeedbackConfig.isQuestChatFeedback());
    assertTrue(FeedbackConfig.isInteractionDebugFeedback());
    assertFalse(ValidationConfig.isStrictRegistryReferences());
    assertFalse(MarkersConfig.isMarkersEnabled());
    assertFalse(MarkersConfig.isAutoQuestMarkers());
    assertEquals(7, MarkersConfig.getMarkerSyncChunkRadius());
    assertEquals(0, PersistenceConfig.getSaveIntervalSeconds());
    assertEquals(UnavailableChoiceMode.LOCK, DialogConfig.getUnavailableChoices());
    assertEquals(DialogSizing.FIXED, DialogConfig.getDialogSizing());
    assertFalse(ClientMarkersConfig.isMarkersEnabled());
    assertEquals(96, ClientMarkersConfig.getRenderDistance());
    assertEquals(5, ClientMarkersConfig.getMaxRendered());
    assertEquals(0.8f, ClientMarkersConfig.getDefaultAlpha());
    assertEquals(0xFF102030, ClientMarkersConfig.getDefaultTint());
  }

  @Test
  void valuesOutsideTheRangeAreLimited() throws IOException {
    this.write("security", "default_command_permission_level=9");
    this.write("markers", "marker_sync_distance=100000");
    this.write("persistence", "save_interval_seconds=-5");
    this.write(
        "markers-client",
        "marker_render_distance=1",
        "marker_max_rendered=0",
        "marker_default_alpha_percent=250");

    loadAll(this.configDirectory);

    assertEquals(4, SecurityConfig.getDefaultCommandPermissionLevel());
    assertEquals(32, MarkersConfig.getMarkerSyncChunkRadius());
    assertEquals(0, PersistenceConfig.getSaveIntervalSeconds());
    assertEquals(8, ClientMarkersConfig.getRenderDistance());
    assertEquals(1, ClientMarkersConfig.getMaxRendered());
    assertEquals(1.0f, ClientMarkersConfig.getDefaultAlpha());
  }

  @Test
  void unreadableValuesFallBackToTheDefault() throws IOException {
    this.write("persistence", "save_interval_seconds=often");
    this.write("dialog", "unavailable_choices=maybe");
    this.write("markers-client", "marker_default_tint=red", "marker_max_rendered=many");

    loadAll(this.configDirectory);

    assertEquals(300, PersistenceConfig.getSaveIntervalSeconds());
    assertEquals(UnavailableChoiceMode.HIDE, DialogConfig.getUnavailableChoices());
    assertEquals(0xFFFFFFFF, ClientMarkersConfig.getDefaultTint());
    assertEquals(32, ClientMarkersConfig.getMaxRendered());
  }

  @Test
  void missingKeysAreAddedWithoutLosingOtherValues() throws IOException {
    Path markers = this.write("markers", "enable_markers=false");

    loadAll(this.configDirectory);

    String updated = Files.readString(markers);
    assertTrue(updated.contains("enable_markers=false"), updated);
    assertTrue(updated.contains("auto_quest_markers=true"), updated);
    assertTrue(updated.contains("marker_sync_distance=64"), updated);
  }
}
