package dev.pugrilla.altmanager.gui;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

/**
 * A full-width settings row, as on a web settings page: icon tile, title, one-line description, and a trailing
 * affordance (a value with a chevron, a toggle switch, or a short action label). The whole row is the click target.
 */
public final class UiRow extends UiButton {
   public static final int HEIGHT = 36;
   private final String title;
   private String description;
   private Ui.Icon rowIcon;
   private Supplier<String> value;
   private String action;
   private BooleanSupplier toggle;
   private boolean chevron;
   private boolean destructive;
   private boolean firstInCard;

   public UiRow(int id, String title, String description) {
      super(id, 0, 0, 200, HEIGHT, "");
      this.title = title;
      this.description = description;
   }

   public UiRow withIcon(Ui.Icon icon) {
      this.rowIcon = icon;
      return this;
   }

   /** Shows a current value followed by a chevron, for rows that open another page or cycle a choice. */
   public UiRow withValue(Supplier<String> value) {
      this.value = value;
      this.chevron = true;
      return this;
   }

   public UiRow navigates() {
      this.chevron = true;
      return this;
   }

   /** A short verb on the right, such as Copy or Check. */
   public UiRow withAction(String action) {
      this.action = action;
      return this;
   }

   public UiRow withToggle(BooleanSupplier state) {
      this.toggle = state;
      return this;
   }

   public UiRow destructive() {
      this.destructive = true;
      return this;
   }

   public UiRow first() {
      this.firstInCard = true;
      return this;
   }

   public void setDescription(String description) {
      this.description = description;
   }

   public void setAction(String action) {
      this.action = action;
   }

   public void place(int x, int y, int width) {
      this.xPosition = x;
      this.yPosition = y;
      this.width = width;
      this.height = HEIGHT;
   }

   @Override
   public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
      if (!this.visible) {
         return;
      }
      this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
      boolean hot = this.hovered && this.enabled;
      float left = this.xPosition;
      float top = this.yPosition;
      float right = left + this.width;
      float bottom = top + this.height;
      if (!this.firstInCard) {
         Ui.separator(left + 8, right - 8, top);
      }
      if (hot) {
         Ui.rounded(left + 2, top + 2, right - 2, bottom - 2, 5, Ui.HOVER);
      }
      int accent = this.destructive ? Ui.DANGER : Ui.ACCENT;
      float x = left + 10;
      if (this.rowIcon != null) {
         float tileTop = top + (this.height - 22) / 2.0F;
         Ui.rounded(x, tileTop, x + 22, tileTop + 22, 5, accent & 0x00FFFFFF | (this.enabled ? 0x24000000 : 0x10000000));
         Ui.icon(this.rowIcon, x + 6, tileTop + 6, 10, this.enabled ? accent : Ui.DIM);
         x += 32;
      }

      // Trailing side first, so the text knows how much room it has.
      float trailingRight = right - 12;
      float trailingLeft = trailingRight;
      if (this.toggle != null) {
         boolean on = this.toggle.getAsBoolean();
         float trackLeft = trailingRight - 24;
         float trackTop = top + (this.height - 13) / 2.0F;
         Ui.rounded(trackLeft, trackTop, trailingRight, trackTop + 13, 6.5F, on ? (this.enabled ? Ui.ACCENT : Ui.ACCENT_DIM) : Ui.BORDER);
         float knob = on ? trailingRight - 11.5F : trackLeft + 1.5F;
         Ui.rounded(knob, trackTop + 1.5F, knob + 10, trackTop + 11.5F, 5, on ? Ui.TEXT_DARK : Ui.MUTED);
         trailingLeft = trackLeft;
      } else {
         if (this.chevron) {
            Ui.icon(Ui.Icon.CHEVRON_RIGHT, trailingRight - 9, top + (this.height - 9) / 2.0F, 9, hot ? Ui.TEXT : Ui.DIM);
            trailingLeft = trailingRight - 13;
         }
         String trailing = this.value != null ? this.value.get() : this.action;
         if (trailing != null && !trailing.isEmpty()) {
            float width = Ui.width(trailing);
            int color = !this.enabled ? Ui.DIM : this.value != null ? Ui.MUTED : hot ? accent : (this.destructive ? Ui.DANGER : Ui.MUTED);
            if (this.action != null && this.value == null) {
               // Action labels read as small buttons.
               float pillLeft = trailingLeft - width - 14;
               Ui.rounded(pillLeft, top + (this.height - 16) / 2.0F, trailingLeft, top + (this.height + 16) / 2.0F, 4, hot ? accent & 0x00FFFFFF | 0x30000000 : Ui.CONTROL);
               Ui.text(trailing, pillLeft + 7, top + (this.height - 8) / 2.0F, color);
               trailingLeft = pillLeft;
            } else {
               Ui.text(trailing, trailingLeft - width, top + (this.height - 8) / 2.0F, color);
               trailingLeft -= width;
            }
         }
      }

      float textWidth = trailingLeft - x - 10;
      int titleColor = !this.enabled ? Ui.DIM : this.destructive ? Ui.DANGER : Ui.TEXT;
      if (this.description == null || this.description.isEmpty()) {
         Ui.text(Ui.fit(this.title, textWidth), x, top + (this.height - 8) / 2.0F, titleColor);
      } else {
         Ui.text(Ui.fit(this.title, textWidth), x, top + 7, titleColor);
         Ui.text(Ui.fit(this.description, textWidth), x, top + 19, Ui.DIM);
      }
      this.mouseDragged(minecraft, mouseX, mouseY);
   }
}
