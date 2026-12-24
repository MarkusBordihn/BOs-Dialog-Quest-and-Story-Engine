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

import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

public record TimeOfDayCondition(int fromTick, int untilTick) implements WorldStateCondition {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "time_of_day");

  private static final int TICKS_PER_DAY = 24000;
  private static final int NIGHT_START_TICK = 13000;
  private static final int NIGHT_END_TICK = 23000;
  private static final TimeOfDayCondition DAY =
      new TimeOfDayCondition(NIGHT_END_TICK, NIGHT_START_TICK);
  private static final TimeOfDayCondition NIGHT =
      new TimeOfDayCondition(NIGHT_START_TICK, NIGHT_END_TICK);

  private static final String FIELD_TIME = "time";
  private static final String FIELD_FROM = "from";
  private static final String FIELD_UNTIL = "until";

  public static Condition parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (json.has(FIELD_FROM) || json.has(FIELD_UNTIL)) {
      return parseRange(json, contentType, id, filePath, issues);
    }

    Optional<String> time =
        JsonFieldReader.readString(json, FIELD_TIME, contentType, id, filePath, issues);
    if (time.isEmpty()) {
      return Condition.NEVER;
    }

    return switch (time.get()) {
      case "day" -> DAY;
      case "night" -> NIGHT;
      default -> {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                contentType,
                id,
                filePath,
                FIELD_TIME,
                Map.of("value", time.get(), "expected", "day or night")));
        yield Condition.NEVER;
      }
    };
  }

  private static Condition parseRange(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<Integer> fromTick =
        readTick(json, FIELD_FROM, contentType, id, filePath, issues);
    Optional<Integer> untilTick =
        readTick(json, FIELD_UNTIL, contentType, id, filePath, issues);
    if (fromTick.isEmpty() || untilTick.isEmpty()) {
      return Condition.NEVER;
    }

    return new TimeOfDayCondition(fromTick.get(), untilTick.get());
  }

  private static Optional<Integer> readTick(
      JsonObject json,
      String field,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<Integer> tick =
        JsonFieldReader.readInt(json, field, contentType, id, filePath, issues);
    if (tick.isPresent() && (tick.get() < 0 || tick.get() > TICKS_PER_DAY)) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              contentType,
              id,
              filePath,
              field,
              Map.of("value", tick.get().toString(), "reason", "tick must be 0 to 24000")));
      return Optional.empty();
    }

    return tick;
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    return conditionContext.player() != null
        && this.containsDayTime(conditionContext.player().level().getDayTime());
  }

  boolean containsDayTime(long dayTime) {
    long tickOfDay = Math.floorMod(dayTime, (long) TICKS_PER_DAY);
    if (this.fromTick <= this.untilTick) {
      return tickOfDay >= this.fromTick && tickOfDay < this.untilTick;
    }

    return tickOfDay >= this.fromTick || tickOfDay < this.untilTick;
  }
}
