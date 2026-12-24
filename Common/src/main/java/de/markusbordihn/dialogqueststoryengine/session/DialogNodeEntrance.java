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

import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.logic.condition.ConditionContext;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

final class DialogNodeEntrance {

  private DialogNodeEntrance() {}

  static Optional<DialogNodeDefinition> resolve(
      DialogDefinition dialog,
      String requestedNodeId,
      Optional<String> choiceFallback,
      ConditionContext conditionContext) {
    DialogNodeDefinition requestedNode = dialog.nodes().get(requestedNodeId);
    if (requestedNode == null || requestedNode.conditions().evaluate(conditionContext)) {
      return Optional.ofNullable(requestedNode);
    }

    Set<String> rejectedNodeIds = new HashSet<>(Set.of(requestedNodeId));
    Optional<String> candidateId = choiceFallback.or(requestedNode::fallbackNext);
    while (candidateId.isPresent() && rejectedNodeIds.add(candidateId.get())) {
      DialogNodeDefinition candidate = dialog.nodes().get(candidateId.get());
      if (candidate == null || candidate.conditions().evaluate(conditionContext)) {
        return Optional.ofNullable(candidate);
      }

      candidateId = candidate.fallbackNext();
    }
    return Optional.empty();
  }
}
