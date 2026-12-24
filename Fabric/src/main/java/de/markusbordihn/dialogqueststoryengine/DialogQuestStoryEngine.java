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

package de.markusbordihn.dialogqueststoryengine;

import de.markusbordihn.dialogqueststoryengine.block.ModBlocks;
import de.markusbordihn.dialogqueststoryengine.config.DialogConfig;
import de.markusbordihn.dialogqueststoryengine.config.FeedbackConfig;
import de.markusbordihn.dialogqueststoryengine.config.MarkersConfig;
import de.markusbordihn.dialogqueststoryengine.config.PersistenceConfig;
import de.markusbordihn.dialogqueststoryengine.config.SecurityConfig;
import de.markusbordihn.dialogqueststoryengine.config.ValidationConfig;
import de.markusbordihn.dialogqueststoryengine.content.DataPackReloadNotifier;
import de.markusbordihn.dialogqueststoryengine.content.ResourceServerEventsFabric;
import de.markusbordihn.dialogqueststoryengine.core.ModBootstrap;
import de.markusbordihn.dialogqueststoryengine.debug.DebugManager;
import de.markusbordihn.dialogqueststoryengine.interaction.InteractionEventHandler;
import de.markusbordihn.dialogqueststoryengine.item.ModItems;
import de.markusbordihn.dialogqueststoryengine.network.FabricServerHandshake;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandler;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManagerType;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepEventHandler;
import de.markusbordihn.dialogqueststoryengine.server.PlayerLifecycle;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.server.commands.CommandManager;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import de.markusbordihn.dialogqueststoryengine.tabs.ModTabs;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.packs.PackType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class DialogQuestStoryEngine implements ModInitializer {

  protected static final Logger log = LogManager.getLogger(Constants.LOG_NAME);

  @Override
  public void onInitialize() {
    log.info("Initializing {} (Fabric) ...", Constants.MOD_NAME);

    if (System.getProperty("fabric.development") != null) {
      DebugManager.setDevelopmentEnvironment(true);
    }
    DebugManager.checkForDebugLogging(Constants.LOG_NAME);

    log.info("{} Constants ...", Constants.LOG_REGISTER_PREFIX);
    Constants.GAME_DIR = FabricLoader.getInstance().getGameDir();
    Constants.CONFIG_DIR = FabricLoader.getInstance().getConfigDir();

    SecurityConfig.load(Constants.CONFIG_DIR);
    MarkersConfig.load(Constants.CONFIG_DIR);
    ValidationConfig.load(Constants.CONFIG_DIR);
    FeedbackConfig.load(Constants.CONFIG_DIR);
    PersistenceConfig.load(Constants.CONFIG_DIR);
    DialogConfig.load(Constants.CONFIG_DIR);
    ModBootstrap.initialize();

    log.info("{} Blocks ...", Constants.LOG_REGISTER_PREFIX);
    ModBlocks.registerModBlocks();

    log.info("{} Items ...", Constants.LOG_REGISTER_PREFIX);
    ModItems.registerModItems();

    log.info("{} Creative Tabs ...", Constants.LOG_REGISTER_PREFIX);
    ModTabs.registerCreativeTabs();

    log.info("{} Network ...", Constants.LOG_REGISTER_PREFIX);
    NetworkHandler.register();
    NetworkHandlerManager.registerNetworkMessages(NetworkHandlerManagerType.SERVER);
    FabricServerHandshake.register();

    log.info("{} Commands ...", Constants.LOG_REGISTER_PREFIX);
    CommandRegistrationCallback.EVENT.register(
        (dispatcher, registryAccess, environment) -> CommandManager.registerCommands(dispatcher));

    log.info("{} Fabric Event Handlers ...", Constants.LOG_REGISTER_PREFIX);
    ServerLifecycleEvents.SERVER_STARTED.register(ServerEvents::handleServerStarting);
    ServerLifecycleEvents.SERVER_STOPPING.register(ServerEvents::handleServerStopping);
    ServerLifecycleEvents.SERVER_STOPPED.register(ServerEvents::handleServerStopped);

    ServerPlayConnectionEvents.JOIN.register(
        (handler, packetSender, server) -> PlayerLifecycle.handleJoin(handler.player));
    ServerPlayConnectionEvents.DISCONNECT.register(
        (handler, server) -> PlayerLifecycle.handleLeave(handler.player));
    ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register(
        (player, origin, destination) -> PlayerLifecycle.handleContextChanged(player));
    ServerPlayerEvents.AFTER_RESPAWN.register(
        (oldPlayer, newPlayer, alive) -> PlayerLifecycle.handleContextChanged(newPlayer));

    InteractionEventHandler.registerEvents();
    QuestStepEventHandler.registerEvents();

    log.info("{} Data Pack Reload Listeners ...", Constants.LOG_REGISTER_PREFIX);
    ResourceServerEventsFabric.registerReloadListeners(
        ResourceManagerHelper.get(PackType.SERVER_DATA));
    DataPackReloadNotifier.subscribe(SessionManager::invalidateAll);

    log.info("{} Server Tick Events ...", Constants.LOG_REGISTER_PREFIX);
    ServerTickEvents.END_SERVER_TICK.register(ServerEvents::handleServerTick);
  }
}
