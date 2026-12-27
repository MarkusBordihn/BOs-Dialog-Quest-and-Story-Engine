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

package de.markusbordihn.dialogqueststoryengine.session;

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.state.DialogMemoryKeys;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public final class DialogMemory {

  private static final DialogMemoryKeys KEYS = DialogMemoryKeys.DEFAULT;

  private DialogMemory() {}

  public static boolean isConsumed(
      PlayerState playerState,
      ResourceLocation dialogId,
      String nodeId,
      DialogChoiceDefinition choice) {
    return choice.once()
        && playerState.hasFact(
            FactScope.PLAYER, KEYS.selectedChoice(dialogId, nodeId, choice.id()));
  }

  public static boolean recordSelection(
      PlayerState playerState,
      ResourceLocation dialogId,
      String nodeId,
      DialogChoiceDefinition choice) {
    return choice.once()
        && remember(playerState, KEYS.selectedChoice(dialogId, nodeId, choice.id()));
  }

  public static boolean recordVisit(
      PlayerState playerState, ResourceLocation dialogId, String nodeId) {
    return remember(playerState, KEYS.visitedNode(dialogId, nodeId));
  }

  public static int pruneUnknown(
      PlayerState playerState, Collection<DialogDefinition> loadedDialogs) {
    Set<String> knownKeys = new HashSet<>();
    for (DialogDefinition dialog : loadedDialogs) {
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        knownKeys.add(KEYS.visitedNode(dialog.id(), node.id()));
        for (DialogChoiceDefinition choice : node.choices()) {
          knownKeys.add(KEYS.selectedChoice(dialog.id(), node.id(), choice.id()));
        }
      }
    }

    List<String> staleKeys =
        playerState.factsForScope(FactScope.PLAYER).keySet().stream()
            .filter(key -> key.startsWith(DialogMemoryKeys.DIALOG_PREFIX))
            .filter(key -> !knownKeys.contains(key))
            .toList();
    staleKeys.forEach(
        key -> PlayerStateService.removeFact(playerState, FactScope.PLAYER, key));
    return staleKeys.size();
  }

  public static int clear(PlayerState playerState) {
    return PlayerStateService.removeFactsWithPrefix(
        playerState, FactScope.PLAYER, DialogMemoryKeys.DIALOG_PREFIX);
  }

  private static boolean remember(PlayerState playerState, String factKey) {
    if (playerState.hasFact(FactScope.PLAYER, factKey)) {
      return false;
    }

    PlayerStateService.setFact(playerState, FactScope.PLAYER, factKey, FactValue.of(true));
    return true;
  }
}
