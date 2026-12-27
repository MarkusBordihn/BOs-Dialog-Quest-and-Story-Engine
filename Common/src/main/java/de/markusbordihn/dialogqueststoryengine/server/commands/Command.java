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

package de.markusbordihn.dialogqueststoryengine.server.commands;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class Command {

  public static final int PERMISSION_LEVEL = 2;

  protected Command() {}

  protected static void sendSuccessMessage(CommandSourceStack source, String message) {
    sendSuccessMessage(source, Component.literal(message));
  }

  protected static void sendSuccessMessage(CommandSourceStack source, MutableComponent message) {
    source.sendSuccess(() -> message.withStyle(ChatFormatting.GREEN), false);
  }

  protected static void sendFailureMessage(CommandSourceStack source, String message) {
    sendFailureMessage(source, Component.literal(message));
  }

  protected static void sendFailureMessage(CommandSourceStack source, MutableComponent message) {
    source.sendFailure(message.withStyle(ChatFormatting.RED));
  }

  protected static void sendInfoMessage(CommandSourceStack source, String message) {
    source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.AQUA), false);
  }
}
