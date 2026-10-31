package dev.pugrilla.altmanager.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.input.Mouse;

/**
 * A vanilla entry list restyled for the Pugrilla look: no dirt texture or edge fades, rows clipped to the list area,
 * and a thin rounded scrollbar. Vanilla still handles scrolling, dragging and clicks.
 */
public abstract class UiList extends GuiListExtended {
   private boolean drawing;
   private boolean drawingRows;
   private int savedRight;

   protected UiList(Minecraft minecraft, int width, int height, int top, int bottom, int slotHeight) {
      super(minecraft, width, height, top, bottom, slotHeight);
   }

   /** Places the list inside an arbitrary rectangle instead of spanning the screen. */
   public void setArea(int left, int top, int right, int bottom, int screenHeight) {
      this.setDimensions(right - left, screenHeight, top, bottom);
      this.setSlotXBoundsFromLeft(left);
   }

   /** X of the six-pixel scrollbar column when the list is not centered on its own area. */
   protected abstract int scrollBarX();

   @Override
   protected final int getScrollBarX() {
      // The vanilla bar is drawn off screen; hit-testing and dragging still use the real column.
      return this.drawing && !this.drawingRows ? -10000 : this.scrollBarX();
   }

   @Override
   protected void drawContainerBackground(Tessellator tessellator) {
   }

   @Override
   protected void overlayBackground(int startY, int endY, int startAlpha, int endAlpha) {
   }

   @Override
   protected void drawSelectionBox(int x, int y, int mouseX, int mouseY) {
      this.drawingRows = true;
      Ui.scissor(this.left, this.top, this.right, this.bottom);
      try {
         super.drawSelectionBox(x, y, mouseX, mouseY);
      } finally {
         Ui.endScissor();
         this.drawingRows = false;
         // Collapse the list horizontally for the rest of the vanilla draw so its black edge fades vanish.
         this.savedRight = this.right;
         this.right = this.left;
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawing = true;
      this.savedRight = this.right;
      try {
         super.drawScreen(mouseX, mouseY, partialTicks);
      } finally {
         this.drawing = false;
         this.right = this.savedRight;
      }
      boolean hot = Mouse.isButtonDown(0) && mouseX >= this.scrollBarX() - 2 && mouseX <= this.scrollBarX() + 8
         && mouseY >= this.top && mouseY <= this.bottom;
      Ui.scrollbar(this.scrollBarX() + 1, this.top + 3, this.bottom - 3, this.getContentHeight(), this.getAmountScrolled(), this.func_148135_f(), hot);
   }
}
