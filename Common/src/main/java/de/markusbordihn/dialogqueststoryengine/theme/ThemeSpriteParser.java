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

package de.markusbordihn.dialogqueststoryengine.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.JsonFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSprite;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSpriteBorder;
import de.markusbordihn.dialogqueststoryengine.data.theme.ThemeSpriteScaling;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

final class ThemeSpriteParser {

  private static final String FIELD_SPRITES = "sprites";

  private ThemeSpriteParser() {}

  static Map<String, ThemeSprite> parseSprites(
      JsonObject jsonObject, ResourceLocation id, String filePath, List<ContentIssue> issues) {
    Map<String, ThemeSprite> sprites = new LinkedHashMap<>();
    if (!jsonObject.has(FIELD_SPRITES)) {
      return sprites;
    }

    Optional<JsonObject> spritesJson =
        JsonFieldReader.readObject(
            jsonObject, FIELD_SPRITES, ContentType.THEME, id, filePath, issues);
    if (spritesJson.isEmpty()) {
      return sprites;
    }

    for (Map.Entry<String, JsonElement> entry : spritesJson.get().entrySet()) {
      String name = entry.getKey();
      String path = FIELD_SPRITES + "." + name;
      if (!entry.getValue().isJsonObject()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                ContentType.THEME,
                id,
                filePath,
                path,
                Map.of("expected", "object")));
        continue;
      }
      parseSprite(entry.getValue().getAsJsonObject(), path, id, filePath, issues)
          .ifPresent(sprite -> sprites.put(name, sprite));
    }
    return sprites;
  }

  private static Optional<ThemeSprite> parseSprite(
      JsonObject spriteJson,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    Optional<ResourceLocation> texture =
        JsonFieldReader.readResourceLocation(
            spriteJson, "texture", ContentType.THEME, id, filePath, issues);
    Optional<Integer> textureWidth =
        JsonFieldReader.readInt(
            spriteJson, "texture_width", ContentType.THEME, id, filePath, issues);
    Optional<Integer> textureHeight =
        JsonFieldReader.readInt(
            spriteJson, "texture_height", ContentType.THEME, id, filePath, issues);
    Optional<Integer> sourceWidth =
        JsonFieldReader.readInt(
            spriteJson, "source_width", ContentType.THEME, id, filePath, issues);
    Optional<Integer> sourceHeight =
        JsonFieldReader.readInt(
            spriteJson, "source_height", ContentType.THEME, id, filePath, issues);
    if (texture.isEmpty()
        || textureWidth.isEmpty()
        || textureHeight.isEmpty()
        || sourceWidth.isEmpty()
        || sourceHeight.isEmpty()) {
      return Optional.empty();
    }

    int u = spriteJson.has("u") ? spriteJson.get("u").getAsInt() : 0;
    int v = spriteJson.has("v") ? spriteJson.get("v").getAsInt() : 0;

    ThemeSpriteScaling scaling = ThemeSpriteScaling.STRETCH;
    if (spriteJson.has("scaling")) {
      Optional<ThemeSpriteScaling> parsed =
          ThemeSpriteScaling.fromKey(spriteJson.get("scaling").getAsString());
      if (parsed.isEmpty()) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_THEME_SPRITE,
                ContentType.THEME,
                id,
                filePath,
                path + ".scaling",
                Map.of("value", spriteJson.get("scaling").getAsString())));
        return Optional.empty();
      }
      scaling = parsed.get();
    }

    ThemeSpriteBorder border = null;
    if (spriteJson.has("border")) {
      Optional<ThemeSpriteBorder> parsedBorder =
          parseBorder(spriteJson.get("border"), path + ".border", id, filePath, issues);
      if (parsedBorder.isEmpty()) {
        return Optional.empty();
      }
      border = parsedBorder.get();
    }

    try {
      return Optional.of(
          new ThemeSprite(
              texture.get(),
              textureWidth.get(),
              textureHeight.get(),
              u,
              v,
              sourceWidth.get(),
              sourceHeight.get(),
              scaling,
              border));
    } catch (IllegalArgumentException e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_THEME_SPRITE,
              ContentType.THEME,
              id,
              filePath,
              path,
              Map.of("reason", e.getMessage())));
      return Optional.empty();
    }
  }

  private static Optional<ThemeSpriteBorder> parseBorder(
      JsonElement element,
      String path,
      ResourceLocation id,
      String filePath,
      List<ContentIssue> issues) {
    try {
      if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
        return Optional.of(ThemeSpriteBorder.all(element.getAsInt()));
      }
      if (element.isJsonObject()) {
        JsonObject borderObject = element.getAsJsonObject();
        int left = borderObject.has("left") ? borderObject.get("left").getAsInt() : 0;
        int top = borderObject.has("top") ? borderObject.get("top").getAsInt() : 0;
        int right = borderObject.has("right") ? borderObject.get("right").getAsInt() : 0;
        int bottom = borderObject.has("bottom") ? borderObject.get("bottom").getAsInt() : 0;
        return Optional.of(new ThemeSpriteBorder(left, top, right, bottom));
      }
    } catch (IllegalArgumentException e) {
      issues.add(
          ContentIssue.of(
              IssueCode.INVALID_THEME_SPRITE,
              ContentType.THEME,
              id,
              filePath,
              path,
              Map.of("reason", e.getMessage())));
      return Optional.empty();
    }
    issues.add(
        ContentIssue.of(
            IssueCode.INVALID_THEME_SPRITE,
            ContentType.THEME,
            id,
            filePath,
            path,
            Map.of("expected", "integer or {left,top,right,bottom}")));
    return Optional.empty();
  }
}
