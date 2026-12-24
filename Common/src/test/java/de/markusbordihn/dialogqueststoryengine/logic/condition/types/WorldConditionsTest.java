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

package de.markusbordihn.dialogqueststoryengine.logic.condition.types;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.condition.HandSelection;
import de.markusbordihn.dialogqueststoryengine.data.condition.WeatherState;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.logic.condition.BuiltinConditions;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionParser;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WorldConditionsTest {

  private final List<ContentIssue> issues = new ArrayList<>();

  @BeforeAll
  static void registerBuiltins() {
    BuiltinConditions.register();
  }

  private Condition parse(String json) {
    return ConditionParser.parse(
        JsonParser.parseString(json),
        ContentType.DIALOG,
        new ResourceLocation("test", "content"),
        "test.json",
        this.issues);
  }

  private void assertRejected(String json, IssueCode expectedCode) {
    assertSame(Condition.NEVER, this.parse(json));
    assertEquals(expectedCode, this.issues.get(this.issues.size() - 1).code());
  }

  @Test
  void nightStartsAndEndsAtItsBoundaries() {
    TimeOfDayCondition night =
        assertInstanceOf(
            TimeOfDayCondition.class,
            this.parse("{\"type\":\"dqse:time_of_day\",\"time\":\"night\"}"));
    TimeOfDayCondition day =
        assertInstanceOf(
            TimeOfDayCondition.class,
            this.parse("{\"type\":\"dqse:time_of_day\",\"time\":\"day\"}"));

    for (long nightTime : new long[] {13000, 18000, 22999, 24000 + 13000}) {
      assertTrue(night.containsDayTime(nightTime), "night at " + nightTime);
      assertFalse(day.containsDayTime(nightTime), "night at " + nightTime);
    }
    for (long daylightTime : new long[] {0, 12999, 23000, 24000}) {
      assertFalse(night.containsDayTime(daylightTime), "day at " + daylightTime);
      assertTrue(day.containsDayTime(daylightTime), "day at " + daylightTime);
    }
  }

  @Test
  void timeRangeIsParsedAndInvalidTimesAreRejected() {
    TimeOfDayCondition morning =
        assertInstanceOf(
            TimeOfDayCondition.class,
            this.parse("{\"type\":\"dqse:time_of_day\",\"from\":0,\"until\":6000}"));
    assertTrue(morning.containsDayTime(0));
    assertFalse(morning.containsDayTime(6000));

    this.assertRejected(
        "{\"type\":\"dqse:time_of_day\",\"time\":\"noon\"}", IssueCode.INVALID_FIELD_TYPE);
    this.assertRejected(
        "{\"type\":\"dqse:time_of_day\",\"from\":1,\"until\":24001}", IssueCode.INVALID_FIELD_TYPE);
    this.assertRejected("{\"type\":\"dqse:time_of_day\",\"from\":1}", IssueCode.MISSING_FIELD);
  }

  @Test
  void thunderIsNotRain() {
    assertEquals(WeatherState.CLEAR, WeatherState.of(false, false));
    assertEquals(WeatherState.CLEAR, WeatherState.of(false, true));
    assertEquals(WeatherState.RAIN, WeatherState.of(true, false));
    assertEquals(WeatherState.THUNDER, WeatherState.of(true, true));
    this.assertRejected(
        "{\"type\":\"dqse:weather\",\"weather\":\"snow\"}", IssueCode.INVALID_FIELD_TYPE);
  }

  @Test
  void experienceLevelBoundsAreInclusive() {
    ExperienceLevelCondition range =
        assertInstanceOf(
            ExperienceLevelCondition.class,
            this.parse("{\"type\":\"dqse:xp_level\",\"min\":5,\"max\":10}"));
    assertFalse(range.containsLevel(4));
    assertTrue(range.containsLevel(5));
    assertTrue(range.containsLevel(10));
    assertFalse(range.containsLevel(11));

    this.assertRejected("{\"type\":\"dqse:xp_level\"}", IssueCode.MISSING_FIELD);
    this.assertRejected(
        "{\"type\":\"dqse:xp_level\",\"min\":5,\"max\":4}", IssueCode.INVALID_FIELD_TYPE);
  }

  @Test
  void itemInHandParsesItemsAndTags() {
    ItemInHandCondition torch =
        assertInstanceOf(
            ItemInHandCondition.class,
            this.parse(
                "{\"type\":\"dqse:item_in_hand\",\"item\":\"minecraft:torch\","
                    + "\"hand\":\"off_hand\"}"));
    assertEquals(HandSelection.OFF_HAND, torch.hand());
    assertTrue(torch.matches(new ItemStack(Items.TORCH)));
    assertFalse(torch.matches(new ItemStack(Items.STICK)));
    assertFalse(torch.matches(ItemStack.EMPTY));

    ItemInHandCondition planks =
        assertInstanceOf(
            ItemInHandCondition.class,
            this.parse("{\"type\":\"dqse:item_in_hand\",\"item\":\"#minecraft:planks\"}"));
    assertTrue(planks.tag());
    assertEquals(HandSelection.MAIN_HAND, planks.hand());

    this.assertRejected(
        "{\"type\":\"dqse:item_in_hand\",\"item\":\"minecraft:not_real\"}",
        IssueCode.UNKNOWN_REGISTRY_REFERENCE);
    this.assertRejected(
        "{\"type\":\"dqse:item_in_hand\",\"item\":\"minecraft:torch\",\"hand\":\"foot\"}",
        IssueCode.INVALID_FIELD_TYPE);
  }
}
