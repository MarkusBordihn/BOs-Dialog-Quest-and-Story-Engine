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

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentParser;
import de.markusbordihn.dialogqueststoryengine.content.interaction.InteractionContentParser;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.interaction.content.InteractionDefinition;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.quest.simulation.QuestChainSimulator;
import de.markusbordihn.dialogqueststoryengine.quest.simulation.QuestChainSimulator.QuestOutcome;
import de.markusbordihn.dialogqueststoryengine.quest.simulation.QuestChainSimulator.QuestSimulationResult;
import de.markusbordihn.dialogqueststoryengine.validation.QuestReferenceValidator;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Bundled dqse_test content is proven completable by the quest chain simulator")
class BundledTestContentSimulationTest {

  private static final String TEST_NAMESPACE = "dqse_test";

  private Map<ResourceLocation, QuestDefinition> registrySnapshot;

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  @AfterEach
  void restoreRegistry() {
    if (this.registrySnapshot != null) {
      QuestRegistryTestSupport.restore(this.registrySnapshot);
    }
  }

  private static JsonObject load(String classpathPath) {
    try (InputStream stream =
        BundledTestContentSimulationTest.class
            .getClassLoader()
            .getResourceAsStream(classpathPath)) {
      Objects.requireNonNull(stream, "Missing bundled test content: " + classpathPath);
      return new Gson()
          .fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static <T> T parse(
      String directory, String name, BiFunction<ResourceLocation, JsonObject, T> parser) {
    return parser.apply(
        new ResourceLocation(TEST_NAMESPACE, name),
        load("data/" + TEST_NAMESPACE + "/dqse/" + directory + "/" + name + ".json"));
  }

  private static List<QuestDefinition> loadQuests() {
    List<QuestDefinition> quests = new ArrayList<>();
    for (String name : List.of("delivery_quest", "chain_intro", "chain_finale")) {
      quests.add(
          parse(
              "quests",
              name,
              (id, json) ->
                  QuestContentParser.parse(id, name + ".json", json).value().orElseThrow()));
    }
    return quests;
  }

  private static List<DialogDefinition> loadDialogs() {
    List<DialogDefinition> dialogs = new ArrayList<>();
    for (String name : List.of("guide", "courier")) {
      dialogs.add(
          parse(
              "dialogs",
              name,
              (id, json) ->
                  DialogContentParser.parse(id, name + ".json", json).value().orElseThrow()));
    }
    return dialogs;
  }

  private static List<InteractionDefinition> loadInteractions() {
    List<InteractionDefinition> interactions = new ArrayList<>();
    for (String name :
        List.of("join_welcome", "area_banner", "compass_message", "paper_dialog", "book_courier")) {
      interactions.add(
          parse(
              "interactions",
              name,
              (id, json) ->
                  InteractionContentParser.parse(id, name + ".json", json).value().orElseThrow()));
    }
    return interactions;
  }

  @Test
  void allBundledTestQuestsAreCompletable() {
    List<QuestDefinition> quests = loadQuests();
    Map<ResourceLocation, QuestDefinition> questsById = new LinkedHashMap<>();
    quests.forEach(definition -> questsById.put(definition.id(), definition));
    this.registrySnapshot = QuestRegistryTestSupport.install(questsById);

    Map<ResourceLocation, QuestSimulationResult> results =
        QuestChainSimulator.simulate(quests, loadDialogs(), loadInteractions());

    for (Map.Entry<ResourceLocation, QuestSimulationResult> resultEntry : results.entrySet()) {
      assertEquals(
          QuestOutcome.COMPLETED,
          resultEntry.getValue().outcome(),
          () ->
              "Quest "
                  + resultEntry.getKey()
                  + " is not completable, incomplete steps: "
                  + resultEntry.getValue().incompleteSteps());
    }
  }

  @Test
  void allBundledTestQuestReferencesResolve() {
    assertTrue(
        QuestReferenceValidator.validateContent(
                loadQuests(), loadDialogs(), loadInteractions(), List.of(), List.of())
            .isEmpty());
  }
}
