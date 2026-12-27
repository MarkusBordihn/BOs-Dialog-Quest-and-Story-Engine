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

package de.markusbordihn.dialogqueststoryengine.content;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.field.CheckedContentParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueSeverity;
import de.markusbordihn.dialogqueststoryengine.data.json.ContentParserGuard;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import java.io.IOException;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public abstract class AbstractJsonContentLoader<T> extends SimpleJsonResourceReloadListener {

  protected static final Logger log = LogManager.getLogger(Constants.LOG_NAME);
  private static final Gson GSON = new Gson();

  private final String resourceRoot;
  private final String directory;

  protected AbstractJsonContentLoader(String resourceRoot, String directory) {
    super(GSON, directory);
    this.resourceRoot = resourceRoot;
    this.directory = directory;
  }

  protected abstract ContentType contentType();

  protected abstract ParseResult<T> parse(ResourceLocation id, String filePath, JsonObject json);

  protected abstract void commit(Map<ResourceLocation, T> loaded);

  protected abstract String contentName();

  protected String contentNamePlural() {
    return this.contentName() + "s";
  }

  protected void beforeLoad() {}

  @Override
  protected final void apply(
      Map<ResourceLocation, JsonElement> jsonEntries,
      ResourceManager resourceManager,
      ProfilerFiller profiler) {
    ContentIssueTracker.clearFor(this.contentType());
    this.beforeLoad();
    this.recordUnreadableFiles(jsonEntries.keySet(), resourceManager);

    Map<ResourceLocation, T> loaded = new LinkedHashMap<>();
    for (Map.Entry<ResourceLocation, JsonElement> fileEntry : jsonEntries.entrySet()) {
      ResourceLocation resourceLocation = fileEntry.getKey();
      String filePath = this.buildFilePath(resourceLocation);

      if (!fileEntry.getValue().isJsonObject()) {
        ContentIssueTracker.record(
            ContentIssue.of(
                IssueCode.JSON_PARSE_FAILED, this.contentType(), resourceLocation, filePath, null));
        log.error(
            "{} {} {} - root element is not a JSON object, skipping.",
            Constants.LOG_PREFIX,
            this.capitalizedName(),
            resourceLocation);
        continue;
      }

      ParseResult<T> result =
          ContentParserGuard.parse(
              this.contentType(),
              resourceLocation,
              filePath,
              fileEntry.getValue().getAsJsonObject(),
              migratedJson ->
                  CheckedContentParser.parse(
                      this.contentType(),
                      resourceLocation,
                      filePath,
                      migratedJson,
                      json -> this.parse(resourceLocation, filePath, json)));

      ContentIssueTracker.recordAll(result.issues());
      logIssues(result.issues());

      if (result.isSuccess()) {
        loaded.put(resourceLocation, result.value().get());
      } else {
        log.error(
            "{} Skipped {} {} - see issues above for details.",
            Constants.LOG_PREFIX,
            this.contentName(),
            resourceLocation);
      }
    }

    this.commit(loaded);

    log.info(
        "{} Loaded {} {}.",
        Constants.LOG_PREFIX,
        loaded.size(),
        loaded.size() == 1 ? this.contentName() : this.contentNamePlural());
  }

  private static void logIssues(List<ContentIssue> issues) {
    for (ContentIssue issue : issues) {
      if (issue.severity() == IssueSeverity.ERROR) {
        log.error("{} {}", Constants.LOG_PREFIX, issue.describe());
      } else if (issue.code() == IssueCode.UNKNOWN_FIELD) {
        log.warn("{} {}", Constants.LOG_PREFIX, issue.describe());
      }
    }
  }

  private void recordUnreadableFiles(
      Set<ResourceLocation> readFileIds, ResourceManager resourceManager) {
    FileToIdConverter fileToIdConverter = FileToIdConverter.json(this.directory);
    fileToIdConverter
        .listMatchingResources(resourceManager)
        .forEach(
            (file, resource) -> {
              ResourceLocation fileId = fileToIdConverter.fileToId(file);
              if (!readFileIds.contains(fileId) && !isReadableJson(resource)) {
                ContentIssueTracker.record(
                    ContentIssue.of(
                        IssueCode.JSON_PARSE_FAILED,
                        this.contentType(),
                        fileId,
                        this.buildFilePath(fileId),
                        null));
              }
            });
  }

  private static boolean isReadableJson(Resource resource) {
    try (Reader reader = resource.openAsReader()) {
      GsonHelper.fromJson(GSON, reader, JsonElement.class);
      return true;
    } catch (IOException | IllegalArgumentException | JsonParseException e) {
      return false;
    }
  }

  private String buildFilePath(ResourceLocation resourceLocation) {
    return this.resourceRoot
        + "/"
        + resourceLocation.getNamespace()
        + "/"
        + this.directory
        + "/"
        + resourceLocation.getPath()
        + ".json";
  }

  private String capitalizedName() {
    String name = this.contentName();
    return name.isEmpty() ? name : Character.toUpperCase(name.charAt(0)) + name.substring(1);
  }
}
