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

package de.markusbordihn.dialogqueststoryengine.data.marker;

import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionGroup;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public record MarkerDefinition(
    ResourceLocation id,
    int schema,
    ResourceLocation itemId,
    MarkerTarget target,
    MarkerAppearance appearance,
    Optional<MarkerStatusText> statusText,
    ConditionGroup visibilityConditions,
    MarkerSource source) {

  private static final String TAG_ID = "Id";
  private static final String TAG_ITEM_ID = "ItemId";
  private static final String TAG_TARGET = "Target";
  private static final String TAG_APPEARANCE = "Appearance";

  public ClientMarker toClientMarker() {
    return new ClientMarker(this.id, this.itemId, this.target, this.appearance, this.statusText);
  }

  public CompoundTag save() {
    CompoundTag tag = new CompoundTag();
    tag.putString(TAG_ID, this.id.toString());
    tag.putString(TAG_ITEM_ID, this.itemId.toString());
    tag.put(TAG_TARGET, this.target.save());
    tag.put(TAG_APPEARANCE, this.appearance.save());
    return tag;
  }

  public static MarkerDefinition load(CompoundTag tag) {
    ResourceLocation id = ResourceLocation.tryParse(tag.getString(TAG_ID));
    ResourceLocation itemId = ResourceLocation.tryParse(tag.getString(TAG_ITEM_ID));
    MarkerTarget target = MarkerTarget.load(tag.getCompound(TAG_TARGET));
    if (id == null || itemId == null || target == null) {
      return null;
    }

    return new MarkerDefinition(
        id,
        1,
        itemId,
        target,
        MarkerAppearance.load(tag.getCompound(TAG_APPEARANCE)),
        Optional.empty(),
        ConditionGroup.ALWAYS_TRUE,
        MarkerSource.COMMAND);
  }
}
