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
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;

public record AdvancementCondition(ResourceLocation advancementId, boolean granted)
    implements WorldStateCondition {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "advancement");

  private static final String FIELD_ADVANCEMENT = "advancement";
  private static final String FIELD_GRANTED = "granted";

  public static Condition parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<ResourceLocation> advancementId =
        JsonFieldReader.readResourceLocation(
            json, FIELD_ADVANCEMENT, contentType, id, filePath, issues);
    if (advancementId.isEmpty()) {
      return Condition.NEVER;
    }

    boolean granted =
        OptionalFieldReader.booleanValue(
            json, FIELD_GRANTED, FIELD_GRANTED, true, contentType, id, filePath, issues);
    return new AdvancementCondition(advancementId.get(), granted);
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    if (conditionContext.player() == null || conditionContext.server() == null) {
      return false;
    }

    Advancement advancement =
        conditionContext.server().getAdvancements().getAdvancement(this.advancementId);
    if (advancement == null) {
      return false;
    }

    return conditionContext.player().getAdvancements().getOrStartProgress(advancement).isDone()
        == this.granted;
  }
}
