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

package de.markusbordihn.dialogqueststoryengine.logic.action.types;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.markusbordihn.dialogqueststoryengine.Constants;
import de.markusbordihn.dialogqueststoryengine.data.ContentType;
import de.markusbordihn.dialogqueststoryengine.data.issue.ContentIssue;
import de.markusbordihn.dialogqueststoryengine.data.issue.IssueCode;
import de.markusbordihn.dialogqueststoryengine.data.json.OptionalFieldReader;
import de.markusbordihn.dialogqueststoryengine.data.text.LocalizedText;
import de.markusbordihn.dialogqueststoryengine.logic.action.Action;
import de.markusbordihn.dialogqueststoryengine.logic.action.ActionContext;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntBiFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record DisplayTitleAction(
    LocalizedText title,
    Optional<LocalizedText> subtitle,
    DisplayTitleMode mode,
    int fadeInTicks,
    int stayTicks,
    int fadeOutTicks)
    implements Action {

  public static final ResourceLocation TYPE_ID =
      new ResourceLocation(Constants.MOD_NAMESPACE, "display_title");

  static final String FIELD_TITLE = "title";
  static final String FIELD_TITLE_KEY = "title_key";
  static final String FIELD_SUBTITLE = "subtitle";
  static final String FIELD_SUBTITLE_KEY = "subtitle_key";
  static final String FIELD_MODE = "mode";
  static final String FIELD_TIMES = "times";
  static final String FIELD_FADE_IN = "fade_in";
  static final String FIELD_STAY = "stay";
  static final String FIELD_FADE_OUT = "fade_out";

  private static final int DEFAULT_FADE_IN_TICKS = 10;
  private static final int DEFAULT_STAY_TICKS = 70;
  private static final int DEFAULT_FADE_OUT_TICKS = 20;

  public enum DisplayTitleMode {
    TITLE,
    ACTIONBAR
  }

  public static Action parse(
      JsonObject jsonObject,
      ContentType contentType,
      ResourceLocation contentId,
      String filePath,
      List<ContentIssue> issues) {
    LocalizedText title =
        parseText(
            jsonObject, FIELD_TITLE, FIELD_TITLE_KEY, contentType, contentId, filePath, issues);
    if (title == null) {
      issues.add(
          ContentIssue.of(IssueCode.MISSING_FIELD, contentType, contentId, filePath, FIELD_TITLE));
      return Action.NOOP;
    }

    boolean hasSubtitle =
        jsonObject.has(FIELD_SUBTITLE) || jsonObject.has(FIELD_SUBTITLE_KEY);
    Optional<LocalizedText> subtitle = Optional.empty();
    if (hasSubtitle) {
      LocalizedText parsedSubtitle =
          parseText(
              jsonObject,
              FIELD_SUBTITLE,
              FIELD_SUBTITLE_KEY,
              contentType,
              contentId,
              filePath,
              issues);
      if (parsedSubtitle == null) {
        return Action.NOOP;
      }
      subtitle = Optional.of(parsedSubtitle);
    }

    DisplayTitleMode mode = DisplayTitleMode.TITLE;
    if (jsonObject.has(FIELD_MODE) && jsonObject.get(FIELD_MODE).isJsonPrimitive()) {
      String modeValue = jsonObject.get(FIELD_MODE).getAsString();
      try {
        mode = DisplayTitleMode.valueOf(modeValue.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException e) {
        issues.add(
            ContentIssue.of(
                IssueCode.INVALID_FIELD_TYPE,
                contentType,
                contentId,
                filePath,
                FIELD_MODE,
                Map.of("value", modeValue, "expected", "title or actionbar")));
        return Action.NOOP;
      }
    }

    JsonObject timesJson =
        OptionalFieldReader.object(
                jsonObject, FIELD_TIMES, FIELD_TIMES, contentType, contentId, filePath, issues)
            .orElseGet(JsonObject::new);
    ToIntBiFunction<String, Integer> ticks =
        (field, defaultTicks) ->
            readTicks(timesJson, field, defaultTicks, contentType, contentId, filePath, issues);
    return new DisplayTitleAction(
        title,
        subtitle,
        mode,
        ticks.applyAsInt(FIELD_FADE_IN, DEFAULT_FADE_IN_TICKS),
        ticks.applyAsInt(FIELD_STAY, DEFAULT_STAY_TICKS),
        ticks.applyAsInt(FIELD_FADE_OUT, DEFAULT_FADE_OUT_TICKS));
  }

  private static LocalizedText parseText(
      JsonObject jsonObject,
      String literalField,
      String keyField,
      ContentType contentType,
      ResourceLocation contentId,
      String filePath,
      List<ContentIssue> issues) {
    boolean hasLiteral =
        jsonObject.has(literalField) && jsonObject.get(literalField).isJsonPrimitive();
    boolean hasKey = jsonObject.has(keyField) && jsonObject.get(keyField).isJsonPrimitive();

    if (hasLiteral && hasKey) {
      issues.add(
          ContentIssue.of(
              IssueCode.LOCALIZED_TEXT_CONFLICT,
              contentType,
              contentId,
              filePath,
              literalField,
              Map.of("conflict", literalField + " and " + keyField)));
      return null;
    }

    if (hasLiteral) {
      String literalValue = jsonObject.get(literalField).getAsString();
      return literalValue.isEmpty() ? null : LocalizedText.literal(literalValue);
    }

    if (hasKey) {
      String keyValue = jsonObject.get(keyField).getAsString();
      return keyValue.isEmpty() ? null : LocalizedText.translatable(keyValue, List.of());
    }

    return null;
  }

  private static int readTicks(
      JsonObject timesJson,
      String field,
      int defaultTicks,
      ContentType contentType,
      ResourceLocation contentId,
      String filePath,
      List<ContentIssue> issues) {
    if (!timesJson.has(field)) {
      return defaultTicks;
    }

    JsonElement element = timesJson.get(field);
    if (element.isJsonPrimitive()
        && element.getAsJsonPrimitive().isNumber()
        && element.getAsInt() >= 0) {
      return element.getAsInt();
    }

    issues.add(
        ContentIssue.of(
            IssueCode.INVALID_FIELD_TYPE,
            contentType,
            contentId,
            filePath,
            FIELD_TIMES + "." + field,
            Map.of("value", element.toString(), "expected", "ticks, 0 or more")));
    return defaultTicks;
  }

  @Override
  public void execute(ActionContext actionContext) {
    ServerPlayer player = actionContext.player();
    if (player == null) {
      return;
    }

    Component titleComponent = resolve(this.title, player);
    if (this.mode == DisplayTitleMode.ACTIONBAR) {
      player.connection.send(new ClientboundSetActionBarTextPacket(titleComponent));
      return;
    }

    player.connection.send(
        new ClientboundSetTitlesAnimationPacket(
            this.fadeInTicks, this.stayTicks, this.fadeOutTicks));
    player.connection.send(new ClientboundSetTitleTextPacket(titleComponent));
    this.subtitle.ifPresent(
        subtitleText ->
            player.connection.send(
                new ClientboundSetSubtitleTextPacket(resolve(subtitleText, player))));
  }

  private static Component resolve(LocalizedText text, ServerPlayer player) {
    if (text.literal()) {
      return Component.literal(text.value().replace("{player}", player.getName().getString()));
    }

    return text.toComponent();
  }
}
