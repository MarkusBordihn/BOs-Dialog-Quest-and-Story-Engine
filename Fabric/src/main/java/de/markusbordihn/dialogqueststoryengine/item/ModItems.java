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

package de.markusbordihn.dialogqueststoryengine.item;

import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.block.ModBlocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ModItems {

  public static final Item INTERACTION_WAND = new InteractionWandItem();
  public static final Item HOLOPAD = new BlockItem(ModBlocks.HOLOPAD, new Item.Properties());
  public static final Item MARKER_EXCLAMATION = new Item(new Item.Properties());
  public static final Item MARKER_QUESTION = new Item(new Item.Properties());
  private static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  private ModItems() {}

  public static void registerModItems() {
    log.info("{} Items ...", Constants.LOG_REGISTER_PREFIX);
    Registry.register(
        BuiltInRegistries.ITEM,
        new ResourceLocation(Constants.MOD_ID, Constants.INTERACTION_WAND),
        INTERACTION_WAND);
    Registry.register(
        BuiltInRegistries.ITEM, new ResourceLocation(Constants.MOD_ID, Constants.HOLOPAD), HOLOPAD);
    Registry.register(
        BuiltInRegistries.ITEM,
        new ResourceLocation(Constants.MOD_ID, Constants.MARKER_EXCLAMATION),
        MARKER_EXCLAMATION);
    Registry.register(
        BuiltInRegistries.ITEM,
        new ResourceLocation(Constants.MOD_ID, Constants.MARKER_QUESTION),
        MARKER_QUESTION);
  }
}
