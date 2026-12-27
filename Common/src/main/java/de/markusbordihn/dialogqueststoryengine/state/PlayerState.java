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

package de.markusbordihn.dialogqueststoryengine.state;

import de.markusbordihn.dialogqueststoryengine.data.quest.QuestState;
import de.markusbordihn.dialogqueststoryengine.data.state.FactScope;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.data.state.StateDependency;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public final class PlayerState {

  private final UUID playerUuid;
  private final EnumMap<FactScope, Map<String, FactValue>> facts;
  private final Map<ResourceLocation, QuestProgress> quests;
  private final StoryProgress stories;
  private final List<PlayerStateChanges> changeRecorders = new ArrayList<>();
  private ResourceLocation trackedQuestId;
  private volatile boolean dirty;

  public PlayerState(UUID playerUuid) {
    this.playerUuid = playerUuid;
    this.facts = new EnumMap<>(FactScope.class);
    for (FactScope scope : FactScope.values()) {
      this.facts.put(scope, new HashMap<>());
    }
    this.quests = new LinkedHashMap<>();
    this.stories =
        new StoryProgress(storyId -> this.recordChange(new StateDependency.Story(storyId)));
    this.dirty = false;
  }

  public UUID playerUuid() {
    return this.playerUuid;
  }

  public StoryProgress stories() {
    return this.stories;
  }

  public boolean isDirty() {
    return this.dirty;
  }

  void clearDirty() {
    this.dirty = false;
  }

  public PlayerStateChanges startRecordingChanges() {
    PlayerStateChanges changes = new PlayerStateChanges();
    this.changeRecorders.add(changes);
    return changes;
  }

  public void stopRecordingChanges(PlayerStateChanges changes) {
    this.changeRecorders.remove(changes);
  }

  void recordChange(StateDependency change) {
    for (PlayerStateChanges changes : this.changeRecorders) {
      changes.record(change);
    }
  }

  public void setFact(FactScope scope, String key, FactValue value) {
    if (value.equals(this.facts.get(scope).put(key, value))) {
      return;
    }

    this.recordChange(new StateDependency.Fact(scope, key));
    this.markDirty();
  }

  public FactValue getFact(FactScope scope, String key) {
    return this.facts.get(scope).get(key);
  }

  public void removeFact(FactScope scope, String key) {
    if (this.facts.get(scope).remove(key) != null) {
      this.recordChange(new StateDependency.Fact(scope, key));
      this.markDirty();
    }
  }

  public boolean hasFact(FactScope scope, String key) {
    return this.facts.get(scope).containsKey(key);
  }

  public Map<String, FactValue> factsForScope(FactScope scope) {
    return Collections.unmodifiableMap(this.facts.get(scope));
  }

  public EnumMap<FactScope, Map<String, FactValue>> allFacts() {
    EnumMap<FactScope, Map<String, FactValue>> snapshot = new EnumMap<>(FactScope.class);
    for (Map.Entry<FactScope, Map<String, FactValue>> entry : this.facts.entrySet()) {
      snapshot.put(entry.getKey(), Collections.unmodifiableMap(entry.getValue()));
    }
    return snapshot;
  }

  public QuestProgress getOrCreateQuest(ResourceLocation questId, QuestState initialState) {
    QuestProgress existing = this.quests.get(questId);
    if (existing != null) {
      return existing;
    }

    QuestProgress created = new QuestProgress(initialState);
    this.putQuestDirect(questId, created);
    return created;
  }

  public QuestProgress getQuest(ResourceLocation questId) {
    return this.quests.get(questId);
  }

  public boolean hasQuest(ResourceLocation questId) {
    return this.quests.containsKey(questId);
  }

  public Map<ResourceLocation, QuestProgress> allQuests() {
    return Collections.unmodifiableMap(this.quests);
  }

  public void putQuestDirect(ResourceLocation questId, QuestProgress questProgress) {
    this.putQuestFromCodec(questId, questProgress);
    this.recordChange(new StateDependency.Quest(questId));
    this.markDirty();
  }

  public QuestProgress removeQuest(ResourceLocation questId) {
    QuestProgress removedProgress = this.quests.remove(questId);
    if (removedProgress != null) {
      removedProgress.detach();
      this.recordChange(new StateDependency.Quest(questId));
      this.markDirty();
    }
    return removedProgress;
  }

  void putQuestFromCodec(ResourceLocation questId, QuestProgress questProgress) {
    QuestProgress replacedProgress = this.quests.put(questId, questProgress);
    if (replacedProgress != null) {
      replacedProgress.detach();
    }
    questProgress.attachTo(this, questId);
  }

  public ResourceLocation trackedQuestId() {
    return this.trackedQuestId;
  }

  public void setTrackedQuestId(ResourceLocation trackedQuestId) {
    this.trackedQuestId = trackedQuestId;
    this.markDirty();
  }

  public void restoreTrackedQuestId(ResourceLocation trackedQuestId) {
    this.trackedQuestId = trackedQuestId;
  }

  public void unlockStory(ResourceLocation storyId) {
    this.stories.unlock(storyId);
    this.markDirty();
  }

  public void markStoryRead(ResourceLocation storyId) {
    this.stories.markRead(storyId);
    this.markDirty();
  }

  public void markDirty() {
    this.dirty = true;
  }
}
