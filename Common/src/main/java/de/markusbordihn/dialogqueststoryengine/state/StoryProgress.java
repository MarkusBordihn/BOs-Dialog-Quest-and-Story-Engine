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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;

public final class StoryProgress {

  private final Set<ResourceLocation> unlocked = new LinkedHashSet<>();
  private final Set<ResourceLocation> read = new LinkedHashSet<>();
  private final Consumer<ResourceLocation> changeListener;
  private int revision;

  public StoryProgress() {
    this(storyId -> {});
  }

  StoryProgress(Consumer<ResourceLocation> changeListener) {
    this.changeListener = changeListener;
  }

  public boolean unlock(ResourceLocation storyId) {
    boolean newlyUnlocked = this.unlocked.add(storyId);
    if (newlyUnlocked) {
      this.changeListener.accept(storyId);
    }
    return newlyUnlocked;
  }

  public boolean markRead(ResourceLocation storyId) {
    this.unlock(storyId);
    boolean newlyRead = this.read.add(storyId);
    if (newlyRead) {
      this.changeListener.accept(storyId);
    }
    return newlyRead;
  }

  public int revision() {
    return this.revision;
  }

  public int bumpRevision() {
    return ++this.revision;
  }

  public void setRevision(int revision) {
    this.revision = revision;
  }

  public boolean isUnlocked(ResourceLocation storyId) {
    return this.unlocked.contains(storyId);
  }

  public boolean isRead(ResourceLocation storyId) {
    return this.read.contains(storyId);
  }

  public Set<ResourceLocation> unlockedIds() {
    return Collections.unmodifiableSet(this.unlocked);
  }

  public Set<ResourceLocation> readIds() {
    return Collections.unmodifiableSet(this.read);
  }
}
