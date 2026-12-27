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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.field.CheckedContentParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.content.marker.MarkerContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.content.story.InteractiveStoryContentParser;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.json.ParseResult;
import de.markusbordihn.dialogqueststoryengine.story.entry.StoryEntryParser;
import de.markusbordihn.dialogqueststoryengine.theme.ThemeParser;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class BundledExampleLoadTest {

  private static final Pattern CONTENT_FILE =
      Pattern.compile(
          "(?:data|assets)/(dqse_example|dqse_test|dialog_quest_and_story_engine)"
              + "/dqse/(\\w+)/(.+)\\.json");
  private static final Map<String, ShippedContent> CONTENT_BY_DIRECTORY =
      Map.of(
          "dialogs", new ShippedContent(ContentType.DIALOG, DialogContentParser::parse),
          "interactions",
              new ShippedContent(ContentType.INTERACTION, InteractionContentParser::parse),
          "interactive_story",
              new ShippedContent(
                  ContentType.INTERACTIVE_STORY, InteractiveStoryContentParser::parse),
          "markers", new ShippedContent(ContentType.MARKER, MarkerContentParser::parse),
          "quests", new ShippedContent(ContentType.QUEST, QuestContentParser::parse),
          "story_entries", new ShippedContent(ContentType.STORY_ENTRY, StoryEntryParser::parse),
          "themes", new ShippedContent(ContentType.THEME, ThemeParser::parse));

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  @TestFactory
  Stream<DynamicTest> everyShippedFileLoadsWithoutIssues() throws IOException, URISyntaxException {
    List<Path> files = new ArrayList<>();
    for (String root : List.of("data", "assets")) {
      ClassLoader classLoader = BundledExampleLoadTest.class.getClassLoader();
      for (URL url : Collections.list(classLoader.getResources(root))) {
        if (url.getProtocol().equals("file")) {
          try (Stream<Path> paths = Files.walk(Path.of(url.toURI()))) {
            paths.filter(Files::isRegularFile).forEach(files::add);
          }
        }
      }
    }

    List<DynamicTest> tests = files.stream().flatMap(BundledExampleLoadTest::loadTest).toList();
    assertTrue(tests.size() > CONTENT_BY_DIRECTORY.size());
    return tests.stream();
  }

  private static Stream<DynamicTest> loadTest(Path file) {
    String filePath = file.toString().replace('\\', '/');
    Matcher matcher = CONTENT_FILE.matcher(filePath);
    if (!matcher.find()) {
      return Stream.empty();
    }

    ShippedContent content = CONTENT_BY_DIRECTORY.get(matcher.group(2));
    ResourceLocation id = new ResourceLocation(matcher.group(1), matcher.group(3));
    return Stream.of(
        DynamicTest.dynamicTest(
            matcher.group(),
            () -> {
              JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
              ParseResult<?> result = content.parse(id, filePath, json);
              assertTrue(result.isSuccess(), () -> "Failed to parse: " + result.issues());
              assertTrue(result.issues().isEmpty(), () -> "Issues: " + result.issues());
              assertEquals(
                  List.of(), JsonSchemaCheck.of(content.contentType()).violations(json));
            }));
  }

  @FunctionalInterface
  private interface ContentParser {

    ParseResult<?> parse(ResourceLocation id, String filePath, JsonObject json);
  }

  private record ShippedContent(ContentType contentType, ContentParser parser) {

    ParseResult<?> parse(ResourceLocation id, String filePath, JsonObject json) {
      return CheckedContentParser.parse(
          this.contentType,
          id,
          filePath,
          json,
          checkedJson -> widen(this.parser.parse(id, filePath, checkedJson)));
    }

    private static ParseResult<Object> widen(ParseResult<?> result) {
      return new ParseResult<>(result.value().map(value -> (Object) value), result.issues());
    }
  }
}
