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

package de.markusbordihn.dialogqueststoryengine.quest.step;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class InventoryItemCounts {

  private final Player player;
  private Map<Item, Integer> counts;

  InventoryItemCounts(Player player) {
    this.player = player;
  }

  int countOf(Item item) {
    if (this.counts == null) {
      this.countItems();
    }
    return this.counts.getOrDefault(item, 0);
  }

  void reset() {
    this.counts = null;
  }

  private void countItems() {
    this.counts = new HashMap<>();
    if (this.player == null) {
      return;
    }

    Inventory inventory = this.player.getInventory();
    for (int i = 0; i < inventory.getContainerSize(); i++) {
      ItemStack itemStack = inventory.getItem(i);
      if (!itemStack.isEmpty()) {
        this.counts.merge(itemStack.getItem(), itemStack.getCount(), Integer::sum);
      }
    }
  }
}
