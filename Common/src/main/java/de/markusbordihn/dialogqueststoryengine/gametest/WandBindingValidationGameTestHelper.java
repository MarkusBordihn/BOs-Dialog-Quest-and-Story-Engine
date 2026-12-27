/*
 * Copyright 2026 Markus Bordihn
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

package de.markusbordihn.dialogqueststoryengine.gametest;

import de.markusbordihn.dialogqueststoryengine.data.action.ActionDataEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionEntry;
import de.markusbordihn.dialogqueststoryengine.data.interaction.InteractionType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssueTracker;
import de.markusbordihn.dialogqueststoryengine.data.saveddata.InteractionSavedData;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.validation.ValidationService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;

public final class WandBindingValidationGameTestHelper {

  private static final int FAILED = 0;
  private static final int PASSED = 1;

  private WandBindingValidationGameTestHelper() {}

  private static InteractionEntry bindingToMissingDialog(
      GameTestHelper helper, UUID entityUUID, String missingDialog) {
    InteractionEntry binding =
        InteractionEntry.forEntityInteract(
            entityUUID,
            InteractionType.RIGHT_CLICK,
            "Pig",
            helper.getLevel().dimension().location());
    binding
        .actionDataSet()
        .add(ActionDataEntry.openDialog(new ResourceLocation("dqse_test", missingDialog)));
    return binding;
  }

  private static long issuesNaming(String missingDialog) {
    return ContentIssueTracker.issues().stream()
        .filter(issue -> issue.describe().contains(missingDialog))
        .count();
  }

  public static void testSavedBindingsAreCheckedOnceAfterServerStart(GameTestHelper helper) {
    String missingDialog = "missing_at_server_start";
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      MinecraftServer server = environment.server();
      InteractionSavedData bindings = InteractionSavedData.get(server);
      bindings.register(bindingToMissingDialog(helper, UUID.randomUUID(), missingDialog));
      int loadedChunks = server.overworld().getChunkSource().getLoadedChunksCount();

      ServerEvents.handleServerStarting(server);
      environment.assertEquals("Reported after start", 1L, issuesNaming(missingDialog));
      environment.assertEquals(
          "No chunk is loaded",
          loadedChunks,
          server.overworld().getChunkSource().getLoadedChunksCount());

      ValidationService.validate();
      environment.assertEquals("Reported once after reload", 1L, issuesNaming(missingDialog));
      ServerEvents.handleServerStarting(server);
      environment.assertEquals("Reported once after restart", 1L, issuesNaming(missingDialog));

      bindings.clearAll();
      ValidationService.validateWandBindings();
      environment.assertEquals("Removed with the binding", 0L, issuesNaming(missingDialog));
    }
  }

  public static void testMissingDialogIsReportedWithThePositionOfTheEntity(GameTestHelper helper) {
    Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 2, 1));
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      InteractionSavedData bindings = InteractionSavedData.get(environment.server());
      bindings.register(bindingToMissingDialog(helper, pig.getUUID(), "does_not_exist"));

      RecordingServerPlayer player = environment.player();
      environment.assertEquals("Validation fails", FAILED, player.runCommand("dqse validate"));
      environment.assertMessage(
          "Position is named", player, "'Pig' at " + pig.blockPosition().toShortString());
      environment.assertMessage(
          "Dialog is named", player, "{dialog=dqse_test:does_not_exist}");

      bindings.clearAll();
      environment.assertEquals(
          "Validation passes again", PASSED, player.runCommand("dqse validate"));
    }
  }
}
