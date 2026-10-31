package dev.pugrilla.altmanager.gui;


import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;

public final class EmptyAccountListEntry implements IGuiListEntry {
   private final String message;

   public EmptyAccountListEntry(String s) {
      this.message = s;
   }

   public void setSelected(int i, int j, int k) {
   }

   public void drawEntry(int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered) {
      String text = Ui.fit(this.message, width - 16);
      Ui.textCentered(text, x + width / 2.0F - 4, y + height / 2.0F - 4, Ui.DIM);
   }

   public boolean mousePressed(int i, int j, int k, int l, int i1, int j1) {
      return false;
   }

   public void mouseReleased(int i, int j, int k, int l, int i1, int j1) {
   }
}
