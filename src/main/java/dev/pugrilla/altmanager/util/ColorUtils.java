package dev.pugrilla.altmanager.util;

import java.awt.Color;

public final class ColorUtils {
   /** Shared palette so every screen reads as one design. */
   public static final int TEXT_PRIMARY = 0xFFF2F2F2;
   public static final int TEXT_SECONDARY = 0xFFA8A8A8;
   public static final int TEXT_MUTED = 0xFF707070;
   public static final int LABEL = 0xFFA0A0A0;
   public static final int SUCCESS = 0xFF9DF3B5;
   public static final int WARNING = 0xFFFFD482;
   public static final int ERROR = 0xFFFF9991;
   public static final int ACCENT = 0xFF61C982;

   private ColorUtils() {
   }

   public static int grayscale(int i) {
      return grayscaleWithAlpha(i, 255);
   }

   public static int grayscaleWithAlpha(int i, int j) {
      return new Color(clamp(i), clamp(i), clamp(i), clamp(j)).getRGB();
   }

   public static int rgba(int red, int green, int blue, int alpha) {
      return new Color(clamp(red), clamp(green), clamp(blue), clamp(alpha)).getRGB();
   }

   public static int darker(int i) {
      return new Color(i).darker().getRGB();
   }

   public static int withAlpha(int i, int j) {
      Color color = new Color(i, false);
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), clamp(j)).getRGB();
   }

   private static int clamp(int value) {
      return Math.max(0, Math.min(255, value));
   }
}
