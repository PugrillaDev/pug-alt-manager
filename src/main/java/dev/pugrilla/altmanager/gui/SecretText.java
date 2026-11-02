package dev.pugrilla.altmanager.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;

/**
 * A value such as an IP drawn as a blurred pill until it is clicked, so it does not show up on streams or
 * screenshots. A click reveals it for a few seconds; clicking again hides it sooner.
 */
final class SecretText {
   private static final long REVEAL_MS = 10_000L;
   private static final long FRAME_MS = 250L;
   private static final Map<String, Long> REVEALED_UNTIL = new HashMap<>();
   private static final List<Box> BOXES = new ArrayList<>();

   private static final class Box {
      final float left;
      final float top;
      final float right;
      final float bottom;
      final String value;
      final long drawnAt;

      Box(float left, float top, float right, float bottom, String value, long drawnAt) {
         this.left = left;
         this.top = top;
         this.right = right;
         this.bottom = bottom;
         this.value = value;
         this.drawnAt = drawnAt;
      }
   }

   private SecretText() {
   }

   static void drawRight(String value, float right, float y, int color) {
      draw(value, right - Ui.width(value), y, color);
   }

   /** Draws the value with its left edge at {@code left}; returns the right edge. */
   static float draw(String value, float left, float y, int color) {
      float right = left + Ui.width(value);
      long now = System.currentTimeMillis();
      float top = y - 1.5F;
      float bottom = y + 9.5F;
      remember(new Box(left - 2, top, right + 2, bottom, value, now));
      Long until = REVEALED_UNTIL.get(value);
      if (until != null && until > now) {
         Ui.text(value, left, y, color);
         return right;
      }
      boolean hovered = isHovered(left - 2, top, right + 2, bottom);
      int rgb = color & 0xFFFFFF;
      Ui.rounded(left - 1, y - 0.5F, right + 1, y + 8.5F, 3, (hovered ? 0x3A : 0x24) << 24 | rgb);
      if (hovered) {
         Ui.textCentered("show", (left + right) / 2, y, Ui.TEXT);
         return right;
      }
      // Soft bars of uneven width read as blurred characters without giving any of them away.
      float x = left + 1.5F;
      for (int i = 0; x < right - 2; i++) {
         float width = Math.min(right - 1.5F - x, 4 + (i * 7 + 3) % 5);
         Ui.rounded(x, y + 2.5F, x + width, y + 5.5F, 1.5F, 0x55 << 24 | rgb);
         x += width + 2;
      }
      return right;
   }

   /** Toggles the secret under the cursor; true when the click landed on one. */
   static boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (button != 0) {
         return false;
      }
      long now = System.currentTimeMillis();
      for (int i = BOXES.size() - 1; i >= 0; i--) {
         Box box = BOXES.get(i);
         if (now - box.drawnAt <= FRAME_MS && mouseX >= box.left && mouseX <= box.right && mouseY >= box.top && mouseY <= box.bottom) {
            Long until = REVEALED_UNTIL.get(box.value);
            if (until != null && until > now) {
               REVEALED_UNTIL.remove(box.value);
            } else {
               REVEALED_UNTIL.put(box.value, now + REVEAL_MS);
            }
            return true;
         }
      }
      return false;
   }

   private static void remember(Box box) {
      for (Iterator<Box> iterator = BOXES.iterator(); iterator.hasNext(); ) {
         Box old = iterator.next();
         if (box.drawnAt - old.drawnAt > FRAME_MS || old.value.equals(box.value) && old.left == box.left && old.top == box.top) {
            iterator.remove();
         }
      }
      BOXES.add(box);
   }

   private static boolean isHovered(float left, float top, float right, float bottom) {
      Minecraft minecraft = Minecraft.getMinecraft();
      ScaledResolution resolution = new ScaledResolution(minecraft);
      float mouseX = Mouse.getX() * resolution.getScaledWidth() / (float)minecraft.displayWidth;
      float mouseY = resolution.getScaledHeight() - Mouse.getY() * resolution.getScaledHeight() / (float)minecraft.displayHeight - 1;
      return mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom;
   }
}
