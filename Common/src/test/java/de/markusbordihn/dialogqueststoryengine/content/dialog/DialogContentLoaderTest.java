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

package de.markusbordihn.dialogqueststoryengine.content.dialog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DialogContentLoaderTest {

  private static final ResourceLocation DIALOG_ID = new ResourceLocation("test", "guide");
  private static final String VALID_DIALOG =
      "{\"schema\":1,\"start_node\":\"start\",\"nodes\":{\"start\":{\"speaker_key\":\"npc\","
          + "\"text_key\":\"text\",\"choices\":[{\"id\":\"bye\",\"label_key\":\"bye\","
          + "\"close\":true}]}}}";

  @TempDir Path packFolder;

  @BeforeEach
  @AfterEach
  void clearContent() {
    DialogContentRegistry.clear();
    ContentIssueTracker.clearAll();
  }

  private void loadDialogFile(String fileContent) throws IOException {
    Path dialogFolder = this.packFolder.resolve("data/test/dqse/dialogs");
    Files.createDirectories(dialogFolder);
    Files.writeString(dialogFolder.resolve("guide.json"), fileContent);
    PreparableReloadListener.PreparationBarrier barrier =
        new PreparableReloadListener.PreparationBarrier() {
          @Override
          public <T> CompletableFuture<T> wait(T value) {
            return CompletableFuture.completedFuture(value);
          }
        };
    try (MultiPackResourceManager resourceManager =
        new MultiPackResourceManager(
            PackType.SERVER_DATA, List.of(new PathPackResources("test", this.packFolder, false)))) {
      new DialogContentLoader()
          .reload(
              barrier,
              resourceManager,
              InactiveProfiler.INSTANCE,
              InactiveProfiler.INSTANCE,
              Runnable::run,
              Runnable::run)
          .join();
    }
  }

  @Test
  void validFileIsLoadedWithoutIssues() throws IOException {
    this.loadDialogFile(VALID_DIALOG);

    assertEquals(1, DialogContentRegistry.all().size());
    assertTrue(ContentIssueTracker.issues().isEmpty());
  }

  @Test
  void fileWithBrokenJsonIsReported() throws IOException {
    this.loadDialogFile("{\"schema\":1,");

    assertTrue(DialogContentRegistry.all().isEmpty());
    assertEquals(
        List.of(IssueCode.JSON_PARSE_FAILED),
        ContentIssueTracker.issues().stream().map(ContentIssue::code).toList());
    assertEquals(DIALOG_ID, ContentIssueTracker.issues().iterator().next().id());
  }
}
