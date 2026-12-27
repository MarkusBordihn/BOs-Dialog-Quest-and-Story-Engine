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
import de.markusbordihn.dialogqueststoryengine.registry.Registries;
import net.minecraft.resources.ResourceLocation;

public final class BuiltinValidators {

  private BuiltinValidators() {}

  public static void register() {
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "dialog_node_references"),
        new DialogNodeReferenceValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "dialog_reachability"),
        new DialogReachabilityValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "dialog_references"),
        new DialogReferenceValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "quest_step_types"),
        new QuestStepValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "quest_prerequisites"),
        new QuestPrerequisiteValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "quest_references"),
        new QuestReferenceValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "quest_chain_simulation"),
        new QuestChainValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "command_actions"),
        new CommandActionValidator());
    Registries.VALIDATORS.register(
        new ResourceLocation(Constants.MOD_NAMESPACE, "wand_bindings"),
        new WandBindingValidator());
  }
}
