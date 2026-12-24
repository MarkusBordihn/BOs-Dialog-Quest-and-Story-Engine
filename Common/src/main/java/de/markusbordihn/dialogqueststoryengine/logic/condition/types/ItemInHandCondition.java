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
import de.markusbordihn.dialogqueststoryengine.data.condition.HandSelection;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.json.RegistryReferenceValidator;
import de.markusbordihn.dialogqueststoryengine.logic.condition.Condition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import de.markusbordihn.dialogqueststoryengine.logic.condition.WorldStateCondition;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

public record ItemInHandCondition(ResourceLocation itemOrTagId, boolean tag, HandSelection hand)
    implements WorldStateCondition {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "item_in_hand");

  private static final String FIELD_ITEM = "item";
  private static final String FIELD_HAND = "hand";
  private static final String TAG_PREFIX = "#";

  public static Condition parse(
      JsonObject json,
      ContentType contentType,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<String> rawItem =
        JsonFieldReader.readString(json, FIELD_ITEM, contentType, id, filePath, issues);
    if (rawItem.isEmpty()) {
      return Condition.NEVER;
    }

    boolean tag = rawItem.get().startsWith(TAG_PREFIX);
    ResourceLocation itemOrTagId =
        ResourceLocation.tryParse(
            tag ? rawItem.get().substring(TAG_PREFIX.length()) : rawItem.get());
    if (itemOrTagId == null) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_RESOURCE_LOCATION,
              contentType,
              id,
              filePath,
              FIELD_ITEM,
              Map.of("value", rawItem.get())));
      return Condition.NEVER;
    }

    if (!tag
        && !RegistryReferenceValidator.requireRegistered(
            BuiltInRegistries.ITEM, itemOrTagId, contentType, id, filePath, FIELD_ITEM, issues)) {
      return Condition.NEVER;
    }

    if (!json.has(FIELD_HAND)) {
      return new ItemInHandCondition(itemOrTagId, tag, HandSelection.MAIN_HAND);
    }

    Optional<HandSelection> hand =
        OptionalFieldReader.enumValue(
            json, FIELD_HAND, FIELD_HAND, HandSelection.class, contentType, id, filePath, issues);
    if (hand.isEmpty()) {
      return Condition.NEVER;
    }

    return new ItemInHandCondition(itemOrTagId, tag, hand.get());
  }

  @Override
  public boolean evaluate(ConditionContext conditionContext) {
    if (conditionContext.player() == null) {
      return false;
    }

    ItemStack mainHand = conditionContext.player().getMainHandItem();
    ItemStack offHand = conditionContext.player().getOffhandItem();
    return switch (this.hand) {
      case MAIN_HAND -> this.matches(mainHand);
      case OFF_HAND -> this.matches(offHand);
      case ANY -> this.matches(mainHand) || this.matches(offHand);
    };
  }

  boolean matches(ItemStack stack) {
    if (stack.isEmpty()) {
      return false;
    }

    return this.tag
        ? stack.is(TagKey.create(Registries.ITEM, this.itemOrTagId))
        : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(this.itemOrTagId);
  }
}
