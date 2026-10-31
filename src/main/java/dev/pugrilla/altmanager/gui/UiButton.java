package dev.pugrilla.altmanager.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

/** A rounded, flat button in the Pugrilla style. */
public class UiButton extends GuiButton {
   public enum Style {
      /** Raised control on a panel. */
      DEFAULT,
      /** Lavender call to action, at most one per view. */
      PRIMARY,
      /** Destructive action. */
      DANGER,
      /** Text only until hovered, for docks and toolbars. */
      GHOST
   }

   private Style style = Style.DEFAULT;
   private Ui.Icon icon;

   public UiButton(int id, int x, int y, String label) {
      super(id, x, y, label);
   }

   public UiButton(int id, int x, int y, int width, int height, String label) {
      super(id, x, y, width, height, label);
   }

   public UiButton primary() {
      this.style = Style.PRIMARY;
      return this;
   }

   public UiButton danger() {
      this.style = Style.DANGER;
      return this;
   }

   public UiButton ghost() {
      this.style = Style.GHOST;
      return this;
   }

   public UiButton icon(Ui.Icon icon) {
      this.icon = icon;
      return this;
   }

   public UiButton style(Style style) {
      this.style = style;
      return this;
   }

   public Style getStyle() {
      return this.style;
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
      int textColor;
      switch (this.style) {
         case PRIMARY:
            Ui.rounded(left, top, right, bottom, 4, !this.enabled ? Ui.CONTROL : hot ? Ui.ACCENT_HOVER : Ui.ACCENT);
            textColor = this.enabled ? Ui.TEXT_DARK : Ui.DIM;
            break;
         case DANGER:
            Ui.rounded(left, top, right, bottom, 4, hot ? 0x40F08A8A : 0x1FF08A8A);
            Ui.outline(left, top, right, bottom, 4, this.enabled ? 0x66F08A8A : Ui.BORDER);
            textColor = this.enabled ? Ui.DANGER : Ui.DIM;
            break;
         case GHOST:
            if (hot) {
               Ui.rounded(left, top, right, bottom, 4, Ui.HOVER);
            }
            textColor = !this.enabled ? Ui.DIM : hot ? Ui.TEXT : Ui.MUTED;
            break;
         default:
            Ui.rounded(left, top, right, bottom, 4, !this.enabled ? 0xFF1A1D25 : hot ? Ui.HOVER : Ui.CONTROL);
            Ui.outline(left, top, right, bottom, 4, hot ? 0xFF3A4150 : Ui.BORDER);
            textColor = this.enabled ? Ui.TEXT : Ui.DIM;
            break;
      }
      String label = this.enabled ? this.displayString : stripFormatting(this.displayString);
      float iconSize = this.icon == null ? 0 : 9;
      float gap = this.icon == null || label.isEmpty() ? 0 : 4;
      float available = this.width - 8 - iconSize - gap;
      String fitted = Ui.fit(label, available);
      float contentWidth = iconSize + gap + Ui.width(fitted);
      float x = left + (this.width - contentWidth) / 2.0F;
      float textY = top + (this.height - 8) / 2.0F;
      if (this.icon != null) {
         Ui.icon(this.icon, x, top + (this.height - iconSize) / 2.0F, iconSize, textColor);
         x += iconSize + gap;
      }
      Ui.text(fitted, x, textY, textColor);
      this.mouseDragged(minecraft, mouseX, mouseY);
   }

   private static String stripFormatting(String text) {
      return text == null ? "" : text.replaceAll("§.", "");
   }
}
