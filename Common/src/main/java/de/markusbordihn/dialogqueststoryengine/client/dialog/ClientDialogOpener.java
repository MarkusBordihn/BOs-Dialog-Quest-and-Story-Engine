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

package de.markusbordihn.dialogqueststoryengine.client.dialog;

import de.markusbordihn.dialogqueststoryengine.client.screen.dialog.DialogScreen;
import de.markusbordihn.dialogqueststoryengine.client.screen.dialog.DialogSessionData;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.DialogSessionPacketType;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

public final class ClientDialogOpener {

  private ClientDialogOpener() {}

  public static void handle(DialogSessionPacket packet) {
    if (packet.type() == DialogSessionPacketType.OPEN_DIALOG) {
      openFromPacket(packet);
    } else {
      navigateCurrentScreen(packet);
    }
  }

  public static void closeSession(UUID sessionId) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.screen instanceof DialogScreen dialogScreen
        && sessionId.equals(dialogScreen.sessionId())) {
      minecraft.setScreen(null);
    }
  }

  public static void handleRejection(UUID sessionId) {
    Minecraft minecraft = Minecraft.getInstance();
    if (minecraft.screen instanceof DialogScreen dialogScreen
        && sessionId.equals(dialogScreen.sessionId())) {
      dialogScreen.onServerRejection();
    }
  }

  private static void openFromPacket(DialogSessionPacket packet) {
    DialogScreen.open(sessionData(packet, packet.dialogId()));
  }

  private static void navigateCurrentScreen(DialogSessionPacket packet) {
    if (Minecraft.getInstance().screen instanceof DialogScreen dialogScreen
        && packet.sessionId().equals(dialogScreen.sessionId())) {
      dialogScreen.navigateToNode(sessionData(packet, dialogScreen.dialogId()));
    }
  }

  private static DialogSessionData sessionData(
      DialogSessionPacket packet, ResourceLocation dialogId) {
    return new DialogSessionData(
        packet.sessionId(),
        dialogId,
        packet.speakerKey(),
        packet.textKey(),
        packet.presentation(),
        packet.choices(),
        packet.revision());
  }
}
