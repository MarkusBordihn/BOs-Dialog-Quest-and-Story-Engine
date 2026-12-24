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

package de.markusbordihn.dialogqueststoryengine.gametest;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public class RecordingServerPlayer extends ServerPlayer {

  private static final int OPERATOR_LEVEL = 2;

  private final List<String> messages = new ArrayList<>();
  private int permissionLevel;

  public RecordingServerPlayer(ServerLevel level, GameProfile gameProfile) {
    super(level.getServer(), level, gameProfile);
  }

  public int runCommand(String command) {
    return this.runCommand(command, OPERATOR_LEVEL);
  }

  public int runCommand(String command, int permissionLevel) {
    this.messages.clear();
    return this.server
        .getCommands()
        .performPrefixedCommand(
            this.createCommandSourceStack().withPermission(permissionLevel), command);
  }

  public List<String> messages() {
    return this.messages;
  }

  public boolean hasMessage(String fragment) {
    return this.messages.stream().anyMatch(message -> message.contains(fragment));
  }

  @Override
  public void sendSystemMessage(Component component, boolean overlay) {
    this.messages.add(component.getString());
    super.sendSystemMessage(component, overlay);
  }

  public void setPermissionLevel(int permissionLevel) {
    this.permissionLevel = permissionLevel;
  }

  @Override
  protected int getPermissionLevel() {
    return this.permissionLevel;
  }

  @Override
  public boolean isSpectator() {
    return false;
  }

  @Override
  public boolean isCreative() {
    return true;
  }
}
