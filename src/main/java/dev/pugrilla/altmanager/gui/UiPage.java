package dev.pugrilla.altmanager.gui;

import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Page chrome for secondary screens: a top bar with the brand mark, title, breadcrumb and a Back button, plus cards. */
public final class UiPage {
   public static final int BAR_HEIGHT = 40;
   public static final int CONTENT_TOP = BAR_HEIGHT + 14;
   public static final int CARD_TITLE = 30;
   public static final int CARD_TITLE_WITH_DESCRIPTION = 42;

   private UiPage() {
   }

   /** Creates the bar's Back button; screens add it to their button list. */
   public static UiButton backButton(int id, GuiScreen screen) {
      return new UiButton(id, screen.width - 12 - 64, (BAR_HEIGHT - 20) / 2, 64, 20, "Back").ghost().icon(Ui.Icon.CLOSE);
   }

   /** Left edge of a centered content column. */
   public static int left(GuiScreen screen, int maxWidth) {
      return (screen.width - width(screen, maxWidth)) / 2;
   }

   public static int width(GuiScreen screen, int maxWidth) {
      return Math.min(screen.width - 32, maxWidth);
   }

   public static void chrome(GuiScreen screen, String crumb, String title) {
      Ui.background(screen);
      Ui.rect(0, 0, screen.width, BAR_HEIGHT, 0x80101219);
      Ui.rect(0, BAR_HEIGHT, screen.width, BAR_HEIGHT + 1, Ui.BORDER_SOFT);
      Ui.brand(14, (BAR_HEIGHT - 20) / 2.0F, 20);
      float x = 44;
      String path = crumb == null ? "Pug Alt Manager" : "Pug Alt Manager  /  " + crumb;
      Ui.text(Ui.fit(path, screen.width - x - 100), x, 9, Ui.DIM);
      Ui.textBold(Ui.fit(Ui.bold(), title, screen.width - x - 100), x, 21, Ui.TEXT);
   }

   /** A content card with a title and an optional description; returns the y where its content starts. */
   public static int card(float left, float top, float right, float bottom, String title, String description) {
      Ui.panel(left, top, right, bottom);
      if (title == null) {
         return (int)top + 8;
      }
      Ui.textBold(title, left + 14, top + 12, Ui.TEXT);
      if (description != null && !description.isEmpty()) {
         Ui.text(Ui.fit(description, right - left - 28), left + 14, top + 24, Ui.DIM);
         return (int)top + CARD_TITLE_WITH_DESCRIPTION;
      }
      return (int)top + CARD_TITLE;
   }

   public static int cardHeight(boolean description, int rows) {
      return (description ? CARD_TITLE_WITH_DESCRIPTION : CARD_TITLE) + rows * UiRow.HEIGHT + 6;
   }

   /** Stacks rows inside a card starting at {@code y}; returns the y after the last row. */
   public static int stack(List<? extends GuiButton> rows, int left, int right, int y) {
      boolean first = true;
      for (GuiButton button : rows) {
         if (button instanceof UiRow) {
            UiRow row = (UiRow)button;
            if (first) {
               row.first();
            }
            row.place(left + 4, y, right - left - 8);
         }
         first = false;
         y += UiRow.HEIGHT;
      }
      return y;
   }

   /** Small uppercase label above a form control. */
   public static void label(String text, float x, float y) {
      Ui.text(text, x, y, Ui.MUTED);
   }
}
