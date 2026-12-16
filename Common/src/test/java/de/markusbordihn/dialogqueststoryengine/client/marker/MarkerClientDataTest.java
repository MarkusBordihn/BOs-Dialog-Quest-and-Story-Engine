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

package de.markusbordihn.dialogqueststoryengine.client.marker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.markusbordihn.dialogqueststoryengine.data.marker.ClientMarker;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerAppearance;
import de.markusbordihn.dialogqueststoryengine.data.marker.MarkerTarget;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class MarkerClientDataTest {

  private static final MarkerTarget TARGET = new MarkerTarget.EntityTarget(new UUID(0, 1));

  private static ClientMarker marker(String path, String item) {
    return new ClientMarker(
        new ResourceLocation("test", path),
        new ResourceLocation(item),
        TARGET,
        MarkerAppearance.DEFAULT,
        Optional.empty());
  }

  @AfterEach
  void tearDown() {
    MarkerClientData.clear();
  }

  @Test
  void deltasUpdateAndRemoveSingleMarkers() {
    ClientMarker first = marker("first", "stone");
    ClientMarker second = marker("second", "stone");
    ClientMarker changedSecond = marker("second", "chest");
    MarkerClientData.apply(true, List.of(first, second), List.of());

    MarkerClientData.apply(false, List.of(changedSecond), List.of(first.id()));

    assertEquals(List.of(changedSecond), MarkerClientData.getMarkers());
  }

  @Test
  void resetReplacesEarlierMarkers() {
    MarkerClientData.apply(true, List.of(marker("old", "stone")), List.of());
    ClientMarker current = marker("new", "stone");

    MarkerClientData.apply(true, List.of(current), List.of());

    assertEquals(List.of(current), MarkerClientData.getMarkers());
  }
}
