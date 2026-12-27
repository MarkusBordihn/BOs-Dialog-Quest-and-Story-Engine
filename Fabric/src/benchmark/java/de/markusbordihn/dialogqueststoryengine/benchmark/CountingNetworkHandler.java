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

package de.markusbordihn.dialogqueststoryengine.benchmark;

import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerInterface;
import de.markusbordihn.dialogqueststoryengine.network.NetworkMessageRecord;
import io.netty.buffer.Unpooled;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

final class CountingNetworkHandler implements NetworkHandlerInterface {

  private final FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer(1 << 20));
  private long packets;
  private long bytes;

  void reset() {
    this.packets = 0;
    this.bytes = 0;
  }

  long packets() {
    return this.packets;
  }

  long bytes() {
    return this.bytes;
  }

  @Override
  public <M extends NetworkMessageRecord> void registerClientNetworkMessageHandler(
      ResourceLocation messageId, Class<M> networkMessage, Function<FriendlyByteBuf, M> creator) {}

  @Override
  public <M extends NetworkMessageRecord> void registerServerNetworkMessageHandler(
      ResourceLocation messageId, Class<M> networkMessage, Function<FriendlyByteBuf, M> creator) {}

  @Override
  public void sendToPlayer(ServerPlayer serverPlayer, NetworkMessageRecord message) {
    this.buffer.clear();
    message.write(this.buffer);
    this.packets++;
    this.bytes += this.buffer.readableBytes();
  }

  @Override
  public void sendToServer(NetworkMessageRecord message) {}
}
