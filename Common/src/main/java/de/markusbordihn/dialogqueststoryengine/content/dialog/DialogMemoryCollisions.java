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

package de.markusbordihn.dialogqueststoryengine.content.dialog;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

final class DialogMemoryCollisions {

  private DialogMemoryCollisions() {}

  static Map<ResourceLocation, String> findCollidingFactKeys(
      Collection<DialogDefinition> dialogs, DialogMemoryKeys keys) {
    Map<String, List<String>> ownersByFactKey = new HashMap<>();
    Map<ResourceLocation, String> collisions = new LinkedHashMap<>();
    List<DialogDefinition> orderedDialogs =
        dialogs.stream().sorted(Comparator.comparing(DialogDefinition::id)).toList();
    for (DialogDefinition dialog : orderedDialogs) {
      Map<String, List<String>> dialogOwners = new HashMap<>();
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        claim(
            keys.visitedNode(dialog.id(), node.id()),
            List.of(dialog.id().toString(), node.id()),
            dialog.id(),
            ownersByFactKey,
            dialogOwners,
            collisions);
        for (DialogChoiceDefinition choice : node.choices()) {
          claim(
              keys.selectedChoice(dialog.id(), node.id(), choice.id()),
              List.of(dialog.id().toString(), node.id(), choice.id()),
              dialog.id(),
              ownersByFactKey,
              dialogOwners,
              collisions);
        }
      }

      if (!collisions.containsKey(dialog.id())) {
        ownersByFactKey.putAll(dialogOwners);
      }
    }
    return collisions;
  }

  private static void claim(
      String factKey,
      List<String> owner,
      ResourceLocation dialogId,
      Map<String, List<String>> acceptedOwners,
      Map<String, List<String>> dialogOwners,
      Map<ResourceLocation, String> collisions) {
    List<String> previousDialogOwner = dialogOwners.putIfAbsent(factKey, owner);
    List<String> previousOwner = acceptedOwners.getOrDefault(factKey, previousDialogOwner);
    if (previousOwner != null && !previousOwner.equals(owner)) {
      collisions.putIfAbsent(dialogId, factKey);
    }
  }
}
