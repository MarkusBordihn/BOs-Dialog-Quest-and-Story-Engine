/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.quest.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.content.quest.QuestContentParser;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Quests are visible unless their visibility condition hides them")
class QuestVisibilityTest {

  private static final ResourceLocation ID = new ResourceLocation("test", "quest");
  private static final String GATE =
      "{\"type\": \"dqse:fact_exists\", \"scope\": \"player\", \"fact\": \"gate\"}";

  @BeforeAll
  static void registerBuiltins() {
    ModBootstrap.initialize();
  }

  private static QuestDefinition quest(String visibilityField) {
    JsonObject json =
        JsonParser.parseString(
                "{\"schema\": 1, \"display\": {\"title_key\": \"t\", \"description_key\": \"d\"},"
                    + " \"logic\": {\"steps\": {\"a\": {\"type\": \"dqse:manual\"}}"
                    + visibilityField
                    + "}}")
            .getAsJsonObject();
    return QuestContentParser.parse(ID, "quest.json", json).value().orElseThrow();
  }

  @Test
  void questWithoutVisibilityIsVisible() {
    PlayerState playerState = new PlayerState(UUID.randomUUID());

    assertTrue(QuestDisplayCatalogService.isVisible(null, playerState, quest("")));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"when\": " + GATE + "}",
        "{\"when\": [" + GATE + "]}",
        "{\"all\": [" + GATE + "]}",
        "{\"any\": [" + GATE + "]}",
        "[" + GATE + "]",
        GATE
      })
  void everyConditionFormHidesUntilItIsMet(String visibility) {
    QuestDefinition quest = quest(", \"visibility\": " + visibility);
    PlayerState playerState = new PlayerState(UUID.randomUUID());
    assertFalse(QuestDisplayCatalogService.isVisible(null, playerState, quest));

    playerState.setFact(FactScope.PLAYER, "gate", FactValue.of(true));
    assertTrue(QuestDisplayCatalogService.isVisible(null, playerState, quest));
  }

  @Test
  void shippedVillagerQuestGetsTheExclamationMarker() throws IOException {
    ResourceLocation questId = new ResourceLocation("dqse_example", "first_quest");
    QuestDefinition quest =
        QuestContentParser.parse(
                questId, "first_quest.json", load("data/dqse_example/dqse/quests/first_quest.json"))
            .value()
            .orElseThrow();
    Map<ResourceLocation, QuestDefinition> snapshot =
        QuestRegistryTestSupport.install(Map.of(questId, quest));
    try {
      List<ClientMarker> markers =
          QuestMarkerDeriver.derive(null, new PlayerState(UUID.randomUUID()));

      assertEquals(
          List.of(new ResourceLocation(Constants.MOD_ID, Constants.MARKER_EXCLAMATION)),
          markers.stream().map(ClientMarker::itemId).toList());
    } finally {
      QuestRegistryTestSupport.restore(snapshot);
    }
  }

  private static JsonObject load(String path) throws IOException {
    try (Reader reader =
        new InputStreamReader(
            Objects.requireNonNull(
                QuestVisibilityTest.class.getClassLoader().getResourceAsStream(path)),
            StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }
}
