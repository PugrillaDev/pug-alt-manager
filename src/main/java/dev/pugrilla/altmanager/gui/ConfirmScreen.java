package dev.pugrilla.altmanager.gui;

import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiYesNoCallback;
import org.lwjgl.input.Keyboard;

/** Drop-in replacement for the vanilla yes/no dialog, drawn as a Pugrilla card. */
public final class ConfirmScreen extends GuiScreen {
   private final GuiYesNoCallback callback;
   private final String question;
   private final String detail;
   private final int id;
   private final boolean destructive;

   public ConfirmScreen(GuiYesNoCallback callback, String question, String detail, int id) {
      this.callback = callback;
      this.question = question;
      this.detail = detail;
      this.id = id;
      String plain = question.replaceAll("§.", "").toLowerCase();
      this.destructive = plain.startsWith("delete") || plain.startsWith("remove");
   }

   private int cardWidth() {
      return Math.min(this.width - 32, 300);
   }

   private int cardTop() {
      return this.height / 2 - 52;
   }

   @Override
   public void initGui() {
      this.fontRendererObj = Ui.font();
      this.buttonList.clear();
      int left = (this.width - this.cardWidth()) / 2;
      int right = left + this.cardWidth();
      int y = this.cardTop() + 78;
      UiButton confirm = new UiButton(0, right - 12 - 90, y, 90, 18, this.destructive ? "Delete" : "Confirm");
      if (this.destructive) {
         confirm.danger();
      } else {
         confirm.primary();
      }
      this.buttonList.add(confirm);
      this.buttonList.add(new UiButton(1, right - 12 - 90 - 6 - 70, y, 70, 18, "Cancel"));
   }

   @Override
   protected void actionPerformed(GuiButton button) throws IOException {
      this.callback.confirmClicked(button.id == 0, this.id);
   }

   @Override
   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_ESCAPE) {
         this.callback.confirmClicked(false, this.id);
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      Ui.background(this);
      int width = this.cardWidth();
      int left = (this.width - width) / 2;
      int top = this.cardTop();
      Ui.panel(left, top, left + width, top + 106);
      Ui.icon(this.destructive ? Ui.Icon.TRASH : Ui.Icon.CHECK, left + 14, top + 14, 12, this.destructive ? Ui.DANGER : Ui.ACCENT);
      List<String> lines = Ui.font().listFormattedStringToWidth(this.question, width - 52);
      float y = top + 15;
      for (String line : lines.subList(0, Math.min(2, lines.size()))) {
         Ui.textBold(line, left + 34, y, Ui.TEXT);
         y += 11;
      }
      if (this.detail != null && !this.detail.isEmpty()) {
         List<String> detailLines = Ui.font().listFormattedStringToWidth(this.detail, width - 52);
         y += 3;
         for (String line : detailLines.subList(0, Math.min(3, detailLines.size()))) {
            Ui.text(line, left + 34, y, Ui.MUTED);
            y += 10;
         }
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
   }
}
