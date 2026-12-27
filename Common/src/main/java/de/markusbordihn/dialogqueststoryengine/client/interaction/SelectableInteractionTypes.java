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

package de.markusbordihn.dialogqueststoryengine.client.interaction;

import de.markusbordihn.dialogqueststoryengine.block.HolopadBlock;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEventType;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class SelectableInteractionTypes {

  private SelectableInteractionTypes() {}

  public static List<InteractionType> forNewEntry(InteractionEntry template) {
    return forNewEntry(template, isHolopad(template));
  }

  public static List<InteractionType> forSavedEntry(InteractionEntry entry) {
    return forSavedEntry(entry, isHolopad(entry));
  }

  static List<InteractionType> forNewEntry(InteractionEntry template, boolean isHolopad) {
    Set<InteractionEventType> usedEventTypes = usedEventTypes(template);
    return Arrays.stream(InteractionType.values())
        .filter(type -> type.isApplicableTo(template.targetKind(), isHolopad))
        .filter(type -> !usedEventTypes.contains(eventType(template, type)))
        .toList();
  }

  static List<InteractionType> forSavedEntry(InteractionEntry entry, boolean isHolopad) {
    Set<InteractionEventType> usedEventTypes = usedEventTypes(entry);
    return Arrays.stream(InteractionType.values())
        .filter(
            type ->
                type == entry.interactionType()
                    || type.isApplicableTo(entry.targetKind(), isHolopad)
                        && (eventType(entry, type) == entry.eventType()
                            || !usedEventTypes.contains(eventType(entry, type))))
        .toList();
  }

  private static InteractionEventType eventType(InteractionEntry entry, InteractionType type) {
    return InteractionEntry.resolveEventType(entry.targetKind(), type);
  }

  private static Set<InteractionEventType> usedEventTypes(InteractionEntry entry) {
    return InteractionClientData.getEntries(entry.targetId()).stream()
        .map(InteractionEntry::eventType)
        .collect(Collectors.toSet());
  }

  private static boolean isHolopad(InteractionEntry entry) {
    ClientLevel level = Minecraft.getInstance().level;
    return level != null
        && entry.blockPos() != null
        && level.dimension().location().equals(entry.dimension())
        && level.getBlockState(entry.blockPos()).getBlock() instanceof HolopadBlock;
  }
}
