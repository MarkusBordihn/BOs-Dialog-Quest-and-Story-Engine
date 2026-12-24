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

package de.markusbordihn.dialogqueststoryengine.validation;

import de.markusbordihn.dialogqueststoryengine.content.dialog.DialogContentRegistry;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogChoiceDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogDefinition;
import de.markusbordihn.dialogqueststoryengine.data.dialog.DialogNodeDefinition;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class DialogNodeReferenceValidator implements ContentValidator {

  @Override
  public ContentType contentType() {
    return ContentType.DIALOG;
  }

  @Override
  public List<ContentIssue> validate() {
    List<ContentIssue> issues = new ArrayList<>();
    for (DialogDefinition dialog : DialogContentRegistry.all()) {
      for (DialogNodeDefinition node : dialog.nodes().values()) {
        String nodePath = "nodes." + node.id();
        this.checkTarget(dialog, node.fallbackNext(), nodePath + ".fallback_next", issues);
        for (DialogChoiceDefinition choice : node.choices()) {
          String choicePath = nodePath + ".choices." + choice.id();
          this.checkTarget(dialog, choice.next(), choicePath + ".next", issues);
          this.checkTarget(dialog, choice.fallbackNext(), choicePath + ".fallback_next", issues);
        }
      }
    }

    return issues;
  }

  private void checkTarget(
      DialogDefinition dialog,
      Optional<String> targetNodeId,
      String fieldPath,
      List<ContentIssue> issues) {
    if (targetNodeId.isEmpty() || dialog.nodes().containsKey(targetNodeId.get())) {
      return;
    }

    issues.add(
        ContentIssue.of(
            IssueCode.MISSING_DIALOG_NODE,
            ContentType.DIALOG,
            dialog.id(),
            "[cross-reference]",
            fieldPath,
            Map.of("next", targetNodeId.get())));
  }
}
