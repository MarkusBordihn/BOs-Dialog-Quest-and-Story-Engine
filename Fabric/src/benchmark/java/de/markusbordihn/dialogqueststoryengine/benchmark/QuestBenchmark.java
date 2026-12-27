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

import com.mojang.authlib.GameProfile;
import de.markusbordihn.dialogqueststoryengine.config.FeedbackConfig;
import de.markusbordihn.dialogqueststoryengine.config.PersistenceConfig;
import de.markusbordihn.dialogqueststoryengine.data.quest.content.QuestDefinition;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.gametest.QuestRegistryTestSupport;
import de.markusbordihn.dialogqueststoryengine.gametest.RecordingServerPlayer;
import de.markusbordihn.dialogqueststoryengine.marker.MarkerSync;
import de.markusbordihn.dialogqueststoryengine.network.NetworkHandlerManager;
import de.markusbordihn.dialogqueststoryengine.quest.runtime.QuestService;
import de.markusbordihn.dialogqueststoryengine.quest.step.QuestStepEvents;
import de.markusbordihn.dialogqueststoryengine.server.PlayerLifecycle;
import de.markusbordihn.dialogqueststoryengine.server.ServerEvents;
import de.markusbordihn.dialogqueststoryengine.state.LoginProgressSync;
import de.markusbordihn.dialogqueststoryengine.state.PlayerState;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStatePersistence;
import de.markusbordihn.dialogqueststoryengine.state.PlayerStateService;
import de.markusbordihn.dialogqueststoryengine.state.QuestCatalogSync;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class QuestBenchmark implements ModInitializer {

  private static final int[] QUEST_COUNTS = {100, 1000, 5000};
  private static final int[] PLAYER_COUNTS = {1, 50};
  private static final int WINDOW_TICKS = 40;
  private static final int SAVE_WINDOW_TICKS = 300;
  private static final int SAVE_INTERVAL_SECONDS = 300;
  private static final int SAVE_WINDOW_START = SAVE_INTERVAL_SECONDS * 20 - 10;
  private static final int MINIMUM_WARMUP_RUNS = 5;
  private static final int MINIMUM_RUNS = 10;
  private static final int MAXIMUM_RUNS = 200;
  private static final long WARMUP_NANOS = 1_500_000_000L;
  private static final long MEASURE_NANOS = 2_500_000_000L;
  private static final int PICKUPS_PER_PLAYER = 5;

  private final CountingNetworkHandler network = new CountingNetworkHandler();
  private final List<String> rows = new ArrayList<>();
  private final List<ServerPlayer> players = new ArrayList<>();
  private MinecraftServer server;
  private ServerLevel level;
  private Field tickCountField;
  private int tickCount = 20;
  private int runCounter;

  @Override
  public void onInitialize() {
    ServerTickEvents.START_SERVER_TICK.register(this::runAndExit);
  }

  private void runAndExit(MinecraftServer startedServer) {
    int exitCode = 0;
    try {
      this.run(startedServer);
    } catch (ReflectiveOperationException | IOException | RuntimeException exception) {
      exception.printStackTrace();
      exitCode = 1;
    }
    System.out.flush();
    Runtime.getRuntime().halt(exitCode);
  }

  private void run(MinecraftServer startedServer) throws ReflectiveOperationException, IOException {
    this.server = startedServer;
    this.level = startedServer.overworld();
    this.level.setDayTime(6000);
    this.tickCountField = MinecraftServer.class.getDeclaredField("tickCount");
    this.tickCountField.setAccessible(true);
    NetworkHandlerManager.registerHandler(this.network);
    FeedbackConfig.configure(false);
    PersistenceConfig.configure(SAVE_INTERVAL_SECONDS);
    this.rows.add(
        "quests,players,operation,runs,total_ms_median,total_ms_p10,total_ms_p90,"
            + "worst_tick_ms_median,worst_tick_ms_p90,packets,bytes");

    for (int questCount : QUEST_COUNTS) {
      this.install(GeneratedQuestContent.quests(questCount));
      for (int playerCount : PLAYER_COUNTS) {
        this.addPlayers(playerCount, questCount);
        this.measureAll(questCount, playerCount);
        this.removePlayers();
      }
    }

    Path resultFile = Path.of(System.getProperty("dqse.benchmark.result", "benchmark.csv"));
    Files.createDirectories(resultFile.toAbsolutePath().getParent());
    Files.write(resultFile, this.rows);
  }

  private void measureAll(int questCount, int playerCount) {
    this.measure(questCount, playerCount, "idle", () -> {});
    this.measure(questCount, playerCount, "chunk change", this::changeChunk);
    this.measure(questCount, playerCount, "kill", this::kill);
    this.measure(questCount, playerCount, "pick-up", this::pickUp);
    this.measure(questCount, playerCount, "fact change", this::changeFact);
    this.measure(questCount, playerCount, "login", this::login);

    List<Map<ResourceLocation, QuestDefinition>> versions =
        List.of(GeneratedQuestContent.quests(questCount), GeneratedQuestContent.quests(questCount));
    this.measure(
        questCount, playerCount, "reload", () -> this.install(versions.get(this.runCounter % 2)));

    this.measure(
        questCount, playerCount, "save", this::markPlayersDirty, SAVE_WINDOW_START, SAVE_WINDOW_TICKS);
  }

  private void install(Map<ResourceLocation, QuestDefinition> quests) {
    QuestRegistryTestSupport.restore(quests);
  }

  private void addPlayers(int playerCount, int questCount) {
    for (int i = 0; i < playerCount; i++) {
      UUID playerUuid = UUID.randomUUID();
      RecordingServerPlayer player =
          new RecordingServerPlayer(
              this.level, new GameProfile(playerUuid, "benchmark-" + this.players.size()));
      Connection connection = new Connection(PacketFlow.SERVERBOUND);
      new EmbeddedChannel(connection);
      this.server.getPlayerList().placeNewPlayer(connection, player);
      player.setPos(i * 8, 64, 0);
      this.players.add(player);

      PlayerState playerState = PlayerStateService.get(playerUuid).orElseThrow();
      int completedCount = questCount * 2 / 5;
      int activeCount = Math.min(50, questCount / 10);
      for (int j = 0; j < completedCount + activeCount; j++) {
        QuestService.forceStartQuest(playerState, GeneratedQuestContent.questId(j));
        if (j < completedCount) {
          QuestService.completeQuest(playerUuid, GeneratedQuestContent.questId(j));
        }
      }
      player.getInventory().clearContent();
    }
  }

  private void removePlayers() {
    for (ServerPlayer player : this.players) {
      PlayerLifecycle.handleLeave(player);
      this.server.getPlayerList().remove(player);
    }
    this.players.clear();
  }

  private void changeChunk() {
    for (ServerPlayer player : this.players) {
      player.setPos(player.getX() + 16, 64, 0);
    }
  }

  private void kill() {
    Zombie zombie = EntityType.ZOMBIE.create(this.level);
    for (ServerPlayer player : this.players) {
      QuestStepEvents.handleEntityKilled(zombie, player.damageSources().playerAttack(player));
    }
  }

  private void pickUp() {
    for (ServerPlayer player : this.players) {
      for (int i = 0; i < PICKUPS_PER_PLAYER; i++) {
        int itemCount = 1 + (this.runCounter * PICKUPS_PER_PLAYER + i) % 64;
        player.getInventory().setItem(0, new ItemStack(Items.OAK_LOG, itemCount));
        QuestStepEvents.handleItemPickup(player);
      }
    }
  }

  private void changeFact() {
    FactValue value = FactValue.of(this.runCounter % 2 == 0);
    for (ServerPlayer player : this.players) {
      PlayerStateService.setFact(
          player.getUUID(), FactScope.PLAYER, GeneratedQuestContent.TOGGLED_FACT, value);
    }
  }

  private void login() {
    for (ServerPlayer player : this.players) {
      QuestCatalogSync.forget(player.getUUID());
      MarkerSync.forget(player.getUUID());
      LoginProgressSync.send(player);
      MarkerSync.sendInitial(player);
    }
  }

  private void markPlayersDirty() {
    for (ServerPlayer player : this.players) {
      PlayerStateService.get(player.getUUID()).orElseThrow().markDirty();
    }
  }

  private void measure(int questCount, int playerCount, String operation, Runnable action) {
    this.measure(questCount, playerCount, operation, action, -1, WINDOW_TICKS);
  }

  private void measure(
      int questCount,
      int playerCount,
      String operation,
      Runnable action,
      int firstTick,
      int windowTicks) {
    this.runFor(action, firstTick, windowTicks, MINIMUM_WARMUP_RUNS, WARMUP_NANOS);
    this.network.reset();
    List<Sample> samples =
        this.runFor(action, firstTick, windowTicks, MINIMUM_RUNS, MEASURE_NANOS);

    double[] totals = samples.stream().mapToDouble(Sample::totalMillis).sorted().toArray();
    double[] worstTicks = samples.stream().mapToDouble(Sample::worstTickMillis).sorted().toArray();
    String row =
        String.format(
            Locale.ROOT,
            "%d,%d,%s,%d,%.3f,%.3f,%.3f,%.3f,%.3f,%d,%d",
            questCount,
            playerCount,
            operation,
            samples.size(),
            quantile(totals, 0.5),
            quantile(totals, 0.1),
            quantile(totals, 0.9),
            quantile(worstTicks, 0.5),
            quantile(worstTicks, 0.9),
            this.network.packets() / samples.size(),
            this.network.bytes() / samples.size());
    this.rows.add(row);
    System.out.println("[benchmark] " + row);
  }

  private List<Sample> runFor(
      Runnable action, int firstTick, int windowTicks, int minimumRuns, long minimumNanos) {
    List<Sample> samples = new ArrayList<>();
    long start = System.nanoTime();
    while (samples.size() < minimumRuns
        || (samples.size() < MAXIMUM_RUNS && System.nanoTime() - start < minimumNanos)) {
      this.runCounter++;
      if (firstTick >= 0) {
        this.tickCount = firstTick;
      }
      samples.add(this.sample(action, windowTicks));
    }
    return samples;
  }

  private Sample sample(Runnable action, int windowTicks) {
    long total = 0;
    long worstTick = 0;
    for (int i = 0; i < windowTicks; i++) {
      this.advanceTickCount();
      long start = System.nanoTime();
      if (i == 0) {
        action.run();
      }
      ServerEvents.handleServerTick(this.server);
      long elapsed = System.nanoTime() - start;
      total += elapsed;
      worstTick = Math.max(worstTick, elapsed);
    }
    this.waitForBackgroundSaves();
    return new Sample(total / 1.0e6, worstTick / 1.0e6);
  }

  private void waitForBackgroundSaves() {
    for (ServerPlayer player : this.players) {
      while (PlayerStatePersistence.isWriting(player.getUUID())) {
        Thread.onSpinWait();
      }
    }
  }

  private void advanceTickCount() {
    try {
      this.tickCountField.setInt(this.server, ++this.tickCount);
    } catch (IllegalAccessException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static double quantile(double[] sortedValues, double quantile) {
    return sortedValues[(int) Math.round((sortedValues.length - 1) * quantile)];
  }

  private record Sample(double totalMillis, double worstTickMillis) {}
}
