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

package de.markusbordihn.dialogqueststoryengine.gametest;

import de.markusbordihn.dialogqueststoryengine.data.session.SessionCloseReason;
import de.markusbordihn.dialogqueststoryengine.data.session.SessionRejectionReason;
import de.markusbordihn.dialogqueststoryengine.data.state.FactValue;
import de.markusbordihn.dialogqueststoryengine.network.message.session.CloseSessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.OpenStorySessionPacket;
import de.markusbordihn.dialogqueststoryengine.network.message.session.SessionRejectedPacket;
import de.markusbordihn.dialogqueststoryengine.session.InteractiveStorySession;
import de.markusbordihn.dialogqueststoryengine.session.Session;
import de.markusbordihn.dialogqueststoryengine.session.SessionManager;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class InteractiveStoryGameTestHelper {

  private static final ResourceLocation STORY_ID = new ResourceLocation("dqse_test", "guide_story");
  private static final ResourceLocation DISPLAY_STORY_ID =
      new ResourceLocation("dqse_example", "builtin_intro");
  private static final String OPENED_FACT = "dqse_test.story_opened";
  private static final String CHOICE_FACT = "dqse_test.story_choice";
  private static final String SECRET_FACT = "dqse_test.story_secret";

  private InteractiveStoryGameTestHelper() {}

  public static void testOpenRunsActionsAndFiltersChoices(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      SessionManager.openStorySession(environment.player(), STORY_ID);
      OpenStorySessionPacket packet = environment.lastPacket(OpenStorySessionPacket.class);
      environment.assertEquals(
          "Packet names the story to show", DISPLAY_STORY_ID, packet.displayStoryId());
      environment.assertEquals(
          "Conditioned choice is hidden", List.of("accept"), packet.allowedChoiceIds());
      environment.assertEquals(
          "On open actions ran", Optional.of(FactValue.of(true)), environment.fact(OPENED_FACT));

      environment.setFact(SECRET_FACT, FactValue.of(true));
      SessionManager.openStorySession(environment.player(), STORY_ID);
      environment.assertEquals(
          "Conditioned choice appears",
          List.of("accept", "secret"),
          environment.lastPacket(OpenStorySessionPacket.class).allowedChoiceIds());
    }
  }

  public static void testChoiceRunsActionsAndClosesSession(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      InteractiveStorySession session =
          SessionManager.openStorySession(environment.player(), STORY_ID);
      UiActionTestDriver.pressChoice(
          environment.player(), session.sessionId(), "accept", session.revision());

      environment.assertEquals(
          "Choice actions ran",
          Optional.of(FactValue.of("accept")),
          environment.fact(CHOICE_FACT));
      environment.assertTrue("Session is closed", !session.isOpen());
      environment.assertEquals(
          "Client is told to close",
          session.sessionId(),
          environment.lastPacket(CloseSessionPacket.class).sessionId());
    }
  }

  public static void testForgedChoicesAreRejected(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      InteractiveStorySession session =
          SessionManager.openStorySession(environment.player(), STORY_ID);
      UiActionTestDriver.pressChoice(
          environment.player(), session.sessionId(), "secret", session.revision());
      assertRejected(environment, SessionRejectionReason.CONDITION_FAILED);

      UiActionTestDriver.pressChoice(
          environment.player(), session.sessionId(), "does_not_exist", session.revision());
      assertRejected(environment, SessionRejectionReason.UNKNOWN_CHOICE);

      environment.assertTrue("Session stays open", session.isOpen());
      environment.assertTrue("No action ran", environment.fact(CHOICE_FACT).isEmpty());
    }
  }

  public static void testForeignPlayerCannotUseSession(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      InteractiveStorySession session =
          SessionManager.openStorySession(environment.player(), STORY_ID);
      RecordingServerPlayer foreignPlayer = environment.addPlayer();

      UiActionTestDriver.pressChoice(
          foreignPlayer, session.sessionId(), "accept", session.revision());
      assertRejected(environment, SessionRejectionReason.WRONG_OWNER);

      UiActionTestDriver.closeSession(foreignPlayer, session.sessionId());
      environment.assertTrue("Foreign close request is ignored", session.isOpen());
    }
  }

  public static void testDimensionChangeClosesSession(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      RecordingServerPlayer player = environment.player();
      ServerLevel nether = environment.server().getLevel(Level.NETHER);
      environment.assertTrue("Test server has a nether", nether != null);
      InteractiveStorySession session = SessionManager.openStorySession(player, STORY_ID);

      Vec3 position = player.position();
      ServerLevel origin = player.serverLevel();
      player.teleportTo(nether, position.x, position.y, position.z, 0.0f, 0.0f);
      environment.assertTrue("Session is closed", !session.isOpen());
      environment.assertEquals(
          "Close reason",
          SessionCloseReason.CONTEXT_CHANGED,
          environment.lastPacket(CloseSessionPacket.class).reason());
      player.teleportTo(origin, position.x, position.y, position.z, 0.0f, 0.0f);
    }
  }

  public static void testExpiredSessionIsClosed(GameTestHelper helper) {
    try (GameTestEnvironment environment = GameTestEnvironment.open(helper)) {
      InteractiveStorySession session =
          SessionManager.openStorySession(environment.player(), STORY_ID);
      SessionManager.expireSessions(environment.server());
      environment.assertTrue("Fresh session stays open", session.isOpen());

      makeExpired(session);
      UiActionTestDriver.pressChoice(
          environment.player(), session.sessionId(), "accept", session.revision());
      environment.assertTrue("Late choice does not run", environment.fact(CHOICE_FACT).isEmpty());
      environment.assertEquals(
          "Late choice closes the session",
          SessionCloseReason.TIMEOUT,
          environment.lastPacket(CloseSessionPacket.class).reason());

      InteractiveStorySession idleSession =
          SessionManager.openStorySession(environment.player(), STORY_ID);
      makeExpired(idleSession);
      SessionManager.expireSessions(environment.server());
      environment.assertTrue("Idle session is closed by the server", !idleSession.isOpen());
    }
  }

  private static void assertRejected(
      GameTestEnvironment environment, SessionRejectionReason reason) {
    environment.assertEquals(
        "Rejection reason", reason, environment.lastPacket(SessionRejectedPacket.class).reason());
  }

  private static void makeExpired(Session session) {
    try {
      Field openedAt = Session.class.getDeclaredField("openedAtMs");
      openedAt.setAccessible(true);
      openedAt.setLong(session, System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1));
    } catch (ReflectiveOperationException exception) {
      throw new IllegalStateException("Failed to age the session", exception);
    }
  }
}
