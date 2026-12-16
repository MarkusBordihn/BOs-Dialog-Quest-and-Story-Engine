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

package de.markusbordihn.dialogqueststoryengine.data.marker;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public sealed interface MarkerTarget
    permits MarkerTarget.EntityTarget, MarkerTarget.EntityTypeTarget, MarkerTarget.BlockTarget {

  String TAG_TARGET_KIND = "TargetKind";
  String TAG_ENTITY_ID = "EntityId";
  String TAG_ENTITY_TYPE = "EntityType";
  String TAG_DIMENSION = "Dimension";
  String TAG_BLOCK_X = "BlockX";
  String TAG_BLOCK_Y = "BlockY";
  String TAG_BLOCK_Z = "BlockZ";

  enum Kind {
    ENTITY,
    ENTITY_TYPE,
    BLOCK
  }

  Kind kind();

  void writeToBuffer(FriendlyByteBuf buffer);

  CompoundTag save();

  static MarkerTarget readFromBuffer(FriendlyByteBuf buffer) {
    Kind kind = buffer.readEnum(Kind.class);
    return switch (kind) {
      case ENTITY -> new EntityTarget(buffer.readUUID());
      case ENTITY_TYPE -> new EntityTypeTarget(buffer.readResourceLocation());
      case BLOCK -> new BlockTarget(buffer.readResourceLocation(), buffer.readBlockPos());
    };
  }

  static MarkerTarget load(CompoundTag tag) {
    Kind kind;
    try {
      kind = Kind.valueOf(tag.getString(TAG_TARGET_KIND));
    } catch (IllegalArgumentException e) {
      return null;
    }

    switch (kind) {
      case ENTITY:
        return tag.hasUUID(TAG_ENTITY_ID) ? new EntityTarget(tag.getUUID(TAG_ENTITY_ID)) : null;
      case ENTITY_TYPE:
        ResourceLocation entityTypeId = ResourceLocation.tryParse(tag.getString(TAG_ENTITY_TYPE));
        return entityTypeId != null ? new EntityTypeTarget(entityTypeId) : null;
      case BLOCK:
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(TAG_DIMENSION));
        if (dimension == null) {
          return null;
        }
        return new BlockTarget(
            dimension,
            new BlockPos(
                tag.getInt(TAG_BLOCK_X), tag.getInt(TAG_BLOCK_Y), tag.getInt(TAG_BLOCK_Z)));
      default:
        return null;
    }
  }

  record EntityTarget(UUID entityId) implements MarkerTarget {
    @Override
    public Kind kind() {
      return Kind.ENTITY;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buffer) {
      buffer.writeEnum(this.kind());
      buffer.writeUUID(this.entityId);
    }

    @Override
    public CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      tag.putString(TAG_TARGET_KIND, this.kind().name());
      tag.putUUID(TAG_ENTITY_ID, this.entityId);
      return tag;
    }
  }

  record EntityTypeTarget(ResourceLocation entityTypeId) implements MarkerTarget {
    @Override
    public Kind kind() {
      return Kind.ENTITY_TYPE;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buffer) {
      buffer.writeEnum(this.kind());
      buffer.writeResourceLocation(this.entityTypeId);
    }

    @Override
    public CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      tag.putString(TAG_TARGET_KIND, this.kind().name());
      tag.putString(TAG_ENTITY_TYPE, this.entityTypeId.toString());
      return tag;
    }
  }

  record BlockTarget(ResourceLocation dimension, BlockPos blockPos) implements MarkerTarget {
    @Override
    public Kind kind() {
      return Kind.BLOCK;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buffer) {
      buffer.writeEnum(this.kind());
      buffer.writeResourceLocation(this.dimension);
      buffer.writeBlockPos(this.blockPos);
    }

    @Override
    public CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      tag.putString(TAG_TARGET_KIND, this.kind().name());
      tag.putString(TAG_DIMENSION, this.dimension.toString());
      tag.putInt(TAG_BLOCK_X, this.blockPos.getX());
      tag.putInt(TAG_BLOCK_Y, this.blockPos.getY());
      tag.putInt(TAG_BLOCK_Z, this.blockPos.getZ());
      return tag;
    }
  }
}
