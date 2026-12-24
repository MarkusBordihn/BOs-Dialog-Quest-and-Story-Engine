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
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BundledTranslationTest {

  private static final List<String> NAMESPACES =
      List.of("dialog_quest_and_story_engine", "dqse_example", "dqse_test");

  private static Path resourceRoot() throws URISyntaxException {
    String languageFile = "assets/dqse_example/lang/en_us.json";
    Path path =
        Path.of(
            Objects.requireNonNull(
                    BundledTranslationTest.class.getClassLoader().getResource(languageFile))
                .toURI());
    return path.getParent().getParent().getParent().getParent();
  }

  private static JsonElement read(Path path) throws IOException {
    return JsonParser.parseString(Files.readString(path));
  }

  private static void collectTranslationKeys(JsonElement element, Set<String> translationKeys) {
    if (element.isJsonArray()) {
      element.getAsJsonArray().forEach(entry -> collectTranslationKeys(entry, translationKeys));
    } else if (element.isJsonObject()) {
      for (Map.Entry<String, JsonElement> field : element.getAsJsonObject().entrySet()) {
        if (field.getKey().endsWith("_key") && field.getValue().isJsonPrimitive()) {
          translationKeys.add(field.getValue().getAsString());
        } else {
          collectTranslationKeys(field.getValue(), translationKeys);
        }
      }
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"en_us", "de_de"})
  @DisplayName("Every text key used by the bundled data packs is translated")
  void bundledTextKeysAreTranslated(String language) throws IOException, URISyntaxException {
    Path root = resourceRoot();
    Set<String> missingKeys = new TreeSet<>();
    try (Stream<Path> paths = Files.walk(root.resolve("data"))) {
      for (Path path : paths.filter(file -> file.toString().endsWith(".json")).toList()) {
        collectTranslationKeys(read(path), missingKeys);
      }
    }
    assertFalse(missingKeys.isEmpty());

    for (String namespace : NAMESPACES) {
      Path languageFile = root.resolve("assets/" + namespace + "/lang/" + language + ".json");
      missingKeys.removeAll(read(languageFile).getAsJsonObject().keySet());
    }

    assertEquals(Set.of(), missingKeys);
  }
}
