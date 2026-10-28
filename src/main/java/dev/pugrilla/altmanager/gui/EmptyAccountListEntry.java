package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.util.ColorUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;

public final class EmptyAccountListEntry implements IGuiListEntry {
   private final String message;

   public EmptyAccountListEntry(String s) {
      this.message = s;
   }

   public void setSelected(int i, int j, int k) {
   }

   public void drawEntry(int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered) {
      Minecraft minecraft = Minecraft.getMinecraft();
      String text = minecraft.fontRendererObj.trimStringToWidth(this.message, width - 8);
      minecraft.fontRendererObj
         .drawStringWithShadow(text, x + width / 2.0F - minecraft.fontRendererObj.getStringWidth(text) / 2.0F - 2, y + height / 2.0F - 4, ColorUtils.TEXT_SECONDARY);
   }

   public boolean mousePressed(int i, int j, int k, int l, int i1, int j1) {
      return false;
   }

   public void mouseReleased(int i, int j, int k, int l, int i1, int j1) {
   }
}
