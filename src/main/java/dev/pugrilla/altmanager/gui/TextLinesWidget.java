package dev.pugrilla.altmanager.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiSlot;

/** A scrollable column of text lines, for reports that do not fit on one screen. */
public final class TextLinesWidget extends GuiSlot {
   public static final int LINE_HEIGHT = 11;

   public static final class Line {
      private final String text;
      private final int color;
      private final int indent;

      public Line(String text, int color, int indent) {
         this.text = text;
         this.color = color;
         this.indent = indent;
      }

      public String getText() { return this.text; }
      public int getColor() { return this.color; }
      public int getIndent() { return this.indent; }
   }

   private List<Line> lines = Collections.emptyList();

   public TextLinesWidget(Minecraft minecraft, int width, int height, int top, int bottom) {
      super(minecraft, width, height, top, bottom, LINE_HEIGHT);
   }

   public void setLines(List<Line> lines) {
      this.lines = new ArrayList<>(lines);
      this.scrollBy(0);
   }

   public List<Line> getLines() {
      return Collections.unmodifiableList(this.lines);
   }

   @Override
   public int getListWidth() {
      return Math.max(220, Math.min(this.width - 40, 520));
   }

   @Override
   protected int getScrollBarX() {
      return this.width / 2 + this.getListWidth() / 2 + 4;
   }

   @Override
   protected int getSize() {
      return this.lines.size();
   }

   @Override
   protected void elementClicked(int index, boolean doubleClick, int mouseX, int mouseY) {
   }

   @Override
   protected boolean isSelected(int index) {
      return false;
   }

   @Override
   protected void drawBackground() {
   }

   @Override
   protected void drawSlot(int index, int x, int y, int height, int mouseX, int mouseY) {
      if (index < 0 || index >= this.lines.size()) {
         return;
      }
      Line line = this.lines.get(index);
      int left = x + line.getIndent() * 10;
      int available = this.getListWidth() - 6 - line.getIndent() * 10;
      String text = this.mc.fontRendererObj.trimStringToWidth(line.getText(), Math.max(20, available));
      this.mc.fontRendererObj.drawStringWithShadow(text, left, y + 1, line.getColor());
   }
}
