package dev.pugrilla.altmanager.gui;

/** Short-lived status messages, shown as a small toast that fades out. */
public final class StatusMessageRenderer {
   private String message;
   private long shownAt;
   private int durationMs;

   public synchronized void setStatus(String message, int durationMs) {
      this.message = message;
      this.shownAt = System.currentTimeMillis();
      this.durationMs = durationMs;
   }

   private int getAlpha() {
      if (this.message == null) {
         return 0;
      }
      long elapsed = System.currentTimeMillis() - this.shownAt - this.durationMs;
      int alpha = elapsed <= 0L ? 255 : (int)Math.max(0L, 255L - 255L * elapsed / 150L);
      if (alpha == 0) {
         this.message = null;
      }
      return alpha;
   }

   /** Toast centered on {@code centerX} with its text baseline area starting at {@code y}. */
   public synchronized void draw(int centerX, int y) {
      this.drawFooter(centerX, y, 360);
   }

   public synchronized void drawFooter(int centerX, int y, int maxWidth) {
      int alpha = this.getAlpha();
      if (alpha <= 0) {
         return;
      }
      String text = Ui.fit(this.message, Math.max(40, maxWidth - 30));
      float width = Ui.width(text) + 26;
      float left = centerX - width / 2.0F;
      float top = y - 4;
      Ui.rounded(left, top, left + width, top + 16, 8, scale(Ui.HEADER, alpha));
      Ui.outline(left, top, left + width, top + 16, 4, scale(Ui.BORDER, alpha));
      Ui.rounded(left + 8, top + 6, left + 12, top + 10, 2, scale(Ui.ACCENT, alpha));
      Ui.text(text, left + 17, top + 4, scale(Ui.TEXT, alpha));
   }

   private static int scale(int color, int alpha) {
      return ((color >>> 24) * alpha / 255) << 24 | color & 0xFFFFFF;
   }
}
