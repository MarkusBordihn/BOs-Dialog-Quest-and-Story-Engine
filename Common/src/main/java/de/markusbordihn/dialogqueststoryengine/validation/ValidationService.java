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

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.registry.ContentValidator;
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ValidationService {

  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private static List<ContentIssue> recordedIssues = List.of();

  private ValidationService() {}

  public static int validate() {
    ContentIssueTracker.removeAll(recordedIssues);
    List<ContentIssue> foundIssues = new ArrayList<>();
    for (ContentValidator validator : Registries.VALIDATORS.values()) {
      foundIssues.addAll(issuesFoundBy(validator));
    }

    ContentIssueTracker.recordAll(foundIssues);
    recordedIssues = List.copyOf(foundIssues);
    return foundIssues.size();
  }

  public static int validateWandBindings() {
    Map<Boolean, List<ContentIssue>> issuesByWandBinding =
        recordedIssues.stream()
            .collect(Collectors.partitioningBy(WandBindingValidator::isWandBindingIssue));
    List<ContentIssue> foundIssues = issuesFoundBy(new WandBindingValidator());
    ContentIssueTracker.removeAll(issuesByWandBinding.get(true));
    ContentIssueTracker.recordAll(foundIssues);
    recordedIssues =
        Stream.concat(issuesByWandBinding.get(false).stream(), foundIssues.stream()).toList();
    if (!foundIssues.isEmpty()) {
      log.warn(
          "{} Found {} issue(s) in interaction wand bindings. Run /dqse validate for details.",
          Constants.LOG_PREFIX,
          foundIssues.size());
    }
    return foundIssues.size();
  }

  private static List<ContentIssue> issuesFoundBy(ContentValidator validator) {
    try {
      return validator.validate();
    } catch (RuntimeException exception) {
      log.error(
          "{} Validator '{}' threw an exception: {}",
          Constants.LOG_PREFIX,
          validator.contentType(),
          exception.getMessage(),
          exception);
      return List.of();
    }
  }

  // MinecraftServer.getAdvancements still holds the old advancements while a reload is running.
  public static int validateWithAdvancements(MinecraftServer server) {
    validate();
    List<ContentIssue> advancementIssues =
        AdvancementReferenceValidator.validate(server.getAdvancements());
    ContentIssueTracker.recordAll(advancementIssues);
    recordedIssues = Stream.concat(recordedIssues.stream(), advancementIssues.stream()).toList();
    return recordedIssues.size();
  }
}
