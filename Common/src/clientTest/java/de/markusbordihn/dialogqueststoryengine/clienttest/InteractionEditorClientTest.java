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

package de.markusbordihn.dialogqueststoryengine.clienttest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.By;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.GameClient.HeldInput;
import de.markusbordihn.clientruntimeinterfacetoolkit.testrunner.Until;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InteractionEditorClientTest extends EditorClientTestBase {

  private static final String TARGET_BLOCK = "minecraft:gold_block";
  private static final By REMOVE_BUTTON = By.text("Remove");
  private static final By NEW_INTERACTION_BUTTON = By.text("+ New Interaction");

  private static void openFloorEditor() {
    client.lookAtPoint(PLATFORM_X + 0.5, STANDING_Y, TARGET_Z + 0.5);
    client.await(Until.ticksElapsed(2));
    client.useHeldItem();
    client.await(
        Until.screenInstanceOf(EDITOR_SCREEN_CLASS), Until.widgetPresent(EDIT_ACTIONS_BUTTON));
  }

  @Test
  @DisplayName("Label and type are saved, loaded again and the interaction can be removed")
  void labelAndTypeAreSavedAndTheInteractionIsRemoved() {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    client.assertLayoutClean();
    client.assertState(Until.not(Until.widgetPresent(REMOVE_BUTTON)));
    client.type(textField(0), "Pressure plate", true);
    selectOption(By.text("Right-click"), "Step on");
    saveInteraction();
    client.await(Until.noScreen());

    openInteractionEditor();
    assertEquals("Pressure plate", client.widget(textField(0)).string("value"));
    client.await(
        Until.widgetPresent(By.text("Step on")), Until.not(Until.widgetEnabled(SAVE_BUTTON)));
    client.clickAndAwait(REMOVE_BUTTON, Until.widgetPresent(DELETE_BUTTON));
    client.saveScreenshot("delete_interaction_confirmation");
    awaitChatLine(() -> client.click(DELETE_BUTTON), "Removed interaction 'Pressure plate'");
    client.await(Until.noScreen());

    openInteractionEditor();
    assertEquals("", client.widget(textField(0)).string("value"));
    client.assertState(Until.not(Until.widgetPresent(REMOVE_BUTTON)));
  }

  @Test
  @DisplayName("A step-on interaction fires when the player walks onto the block")
  void stepOnInteractionFiresWhenWalkingOntoTheBlock() {
    standOnPlatform(PLATFORM_X, 0, 0.0f, 0.0f);
    client.equip(INTERACTION_WAND);
    openFloorEditor();
    selectOption(By.text("Right-click"), "Step on");
    saveInteraction();
    client.await(Until.noScreen());
    openFloorEditor();
    openActionEditor();
    fillAction("Send Message", "The floor creaks.", null);
    addActionAndAwaitSummary("Send Message: The floor creaks.");
    saveInteraction();
    closeEditor();
    client.clearInventory();
    client.teleport(PLATFORM_X + 0.5, STANDING_Y, 0.5, 0.0f, 0.0f);

    awaitChatLine(
        () -> {
          try (HeldInput walking = client.holdBinding("key.forward")) {
            client.await(Until.movedBeyond(3.0));
          }
        },
        "The floor creaks.");
  }

  @Test
  @DisplayName("The wand opens the editor on a villager and the action runs on right-click")
  void wandConfiguresAVillager() {
    standOnPlatform(PLATFORM_X, 0, 0.0f, 0.0f);
    UUID villager =
        client.spawnEntity(
            "minecraft:villager", PLATFORM_X + 0.5, STANDING_Y, TARGET_Z + 0.5, true);
    client.equip(INTERACTION_WAND);
    client.lookAtEntity(villager);
    client.useHeldItem();
    client.await(
        Until.screenInstanceOf(EDITOR_SCREEN_CLASS), Until.widgetPresent(By.text("ENTITY")));
    client.click(By.text("Right-click"));
    client.await(
        Until.not(Until.widgetPresent(HOME_BUTTON)),
        Until.not(Until.widgetPresent(By.text("Step on"))),
        Until.not(Until.widgetPresent(By.text("Open holopad"))));
    client.clickAndAwait(By.text("Right-click"), Until.widgetPresent(HOME_BUTTON));
    openActionEditor();
    fillAction("Send Message", "Nice day for trading.", null);
    addActionAndAwaitSummary("Send Message: Nice day for trading.");
    saveInteraction();
    closeEditor();
    client.clearInventory();
    client.lookAtEntity(villager);

    awaitChatLine(client::useHeldItem, "Nice day for trading.");

    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.closeAllScreens();
    client.removeEntity(villager);
  }

  @Test
  @DisplayName("A block with two bound interactions asks which one to edit")
  void blockWithTwoInteractionsShowsTheSelection() {
    placeTargetBlock(TARGET_BLOCK);
    client.clearInventory();
    runModCommand("dqse bind right_click First binding");
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    runModCommand("dqse bind step_on Second binding");
    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(Until.ticksElapsed(FRAME_SETTLE_TICKS));
    client.equip(INTERACTION_WAND);

    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(
        Until.widgetPresent(By.text("Right-click - First binding")),
        Until.widgetPresent(By.text("Step on - Second binding")));
    client.saveScreenshot("interaction_select");
    client.assertLayoutClean();

    client.clickAndAwait(
        By.text("Step on - Second binding"), Until.widgetPresent(EDIT_ACTIONS_BUTTON));
    assertEquals("Second binding", client.widget(textField(0)).string("value"));
    client.pressKey("escape");
    client.await(
        Until.widgetPresent(NEW_INTERACTION_BUTTON),
        Until.not(Until.widgetEnabled(NEW_INTERACTION_BUTTON)));
  }

  @Test
  @DisplayName("A second interaction can be added from the first one and both stay")
  void secondInteractionIsAddedWithoutRemovingTheFirst() {
    placeTargetBlock(TARGET_BLOCK);
    openInteractionEditor();
    client.type(textField(0), "First binding", true);
    saveInteraction();
    client.await(Until.noScreen());

    openInteractionEditor();
    client.await(Until.widgetEnabled(NEW_INTERACTION_BUTTON));
    client.saveScreenshot("interaction_editor_saved");
    client.assertLayoutClean();
    client.clickAndAwait(
        NEW_INTERACTION_BUTTON,
        Until.not(Until.widgetPresent(REMOVE_BUTTON)),
        Until.widgetPresent(By.text("Step on")));
    assertEquals("", client.widget(textField(0)).string("value"));
    client.type(textField(0), "Second binding", true);
    saveInteraction();
    client.await(
        Until.widgetPresent(REMOVE_BUTTON),
        Until.not(Until.widgetEnabled(NEW_INTERACTION_BUTTON)));
    closeEditor();

    client.useOnBlock(PLATFORM_X, STANDING_Y, TARGET_Z);
    client.await(
        Until.widgetPresent(By.text("Right-click - First binding")),
        Until.widgetPresent(By.text("Step on - Second binding")));
  }
}
