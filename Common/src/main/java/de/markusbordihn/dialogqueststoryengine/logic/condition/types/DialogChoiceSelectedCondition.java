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
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public record DialogChoiceSelectedCondition(
    ResourceLocation dialogId, String nodeId, String choiceId, boolean selected)
    implements Condition {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "dialog_choice_selected");

  private static final String FIELD_DIALOG = "dialog";
  private static final String FIELD_NODE = "node";
  private static final String FIELD_CHOICE = "choice";
  private static final String FIELD_SELECTED = "selected";

  public static Condition parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<ResourceLocation> dialogId =
        JsonFieldReader.readResourceLocation(
            json, FIELD_DIALOG, contentType, id, filePath, issues);
    Optional<String> nodeId =
        JsonFieldReader.readString(json, FIELD_NODE, contentType, id, filePath, issues);
    Optional<String> choiceId =
        JsonFieldReader.readString(json, FIELD_CHOICE, contentType, id, filePath, issues);
    if (dialogId.isEmpty() || nodeId.isEmpty() || choiceId.isEmpty()) {
      return Condition.NEVER;
    }

    boolean selected =
        OptionalFieldReader.booleanValue(
            json, FIELD_SELECTED, FIELD_SELECTED, true, contentType, id, filePath, issues);
    return new DialogChoiceSelectedCondition(
        dialogId.get(), nodeId.get(), choiceId.get(), selected);
  }

  @Override
  public Set<StateDependency> dependencies() {
    return Set.of(new StateDependency.Fact(FactScope.PLAYER, this.factKey()));
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    return conditionContext.playerState().hasFact(FactScope.PLAYER, this.factKey())
        == this.selected;
  }

  private String factKey() {
    return DialogMemoryKeys.DEFAULT.selectedChoice(this.dialogId, this.nodeId, this.choiceId);
  }
}
