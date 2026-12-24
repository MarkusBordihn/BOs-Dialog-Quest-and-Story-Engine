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

public record ExperienceLevelCondition(int minimumLevel, int maximumLevel)
    implements WorldStateCondition {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "xp_level");

  private static final String FIELD_MINIMUM = "min";
  private static final String FIELD_MAXIMUM = "max";

  public static Condition parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    if (!json.has(FIELD_MINIMUM) && !json.has(FIELD_MAXIMUM)) {
      issues.add(
          ContentIssue.of(IssueCode.MISSING_FIELD, contentType, id, filePath, FIELD_MINIMUM));
      return Condition.NEVER;
    }

    Optional<Integer> minimumLevel =
        json.has(FIELD_MINIMUM)
            ? JsonFieldReader.readInt(json, FIELD_MINIMUM, contentType, id, filePath, issues)
            : Optional.of(0);
    Optional<Integer> maximumLevel =
        json.has(FIELD_MAXIMUM)
            ? JsonFieldReader.readInt(json, FIELD_MAXIMUM, contentType, id, filePath, issues)
            : Optional.of(Integer.MAX_VALUE);
    if (minimumLevel.isEmpty() || maximumLevel.isEmpty()) {
      return Condition.NEVER;
    }

    if (minimumLevel.get() > maximumLevel.get()) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_FIELD_TYPE,
              contentType,
              id,
              filePath,
              FIELD_MAXIMUM,
              Map.of("reason", "max must not be lower than min")));
      return Condition.NEVER;
    }

    return new ExperienceLevelCondition(minimumLevel.get(), maximumLevel.get());
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    return conditionContext.player() != null
        && this.containsLevel(conditionContext.player().experienceLevel);
  }

  boolean containsLevel(int level) {
    return level >= this.minimumLevel && level <= this.maximumLevel;
  }
}
