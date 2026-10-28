package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountType;
import dev.pugrilla.altmanager.util.ColorUtils;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;

/** A tab-style label used to pick the account type on the add screen. */
class AccountTypeButton {
   private final AddAccountScreen parent;
   private final int x;
   private final int y;
   private final AccountType accountType;
   private final int textWidth;

   AccountTypeButton(AddAccountScreen parent, int x, int y, AccountType accountType) {
      this.parent = parent;
      this.x = x;
      this.y = y;
      this.accountType = accountType;
      this.textWidth = parent.mc.fontRendererObj.getStringWidth(this.getName());
   }

   public AccountType getAccountType() {
      return this.accountType;
   }

   public int getX() {
      return this.x;
   }

   public int getY() {
      return this.y;
   }

   public String getName() {
      return this.accountType.getName();
   }

   public boolean isSelected() {
      return this.parent.getAltManager().getStorageManager().getSelectedAddAccountType() == this.accountType;
   }

   public void draw(int mouseX, int mouseY) {
      boolean hovered = this.isHovered(mouseX, mouseY);
      boolean selected = this.isSelected();
      int color = selected ? ColorUtils.TEXT_PRIMARY : hovered ? ColorUtils.grayscale(215) : ColorUtils.grayscale(150);
      this.parent.mc.fontRendererObj.drawStringWithShadow(this.getName(), this.x, this.y, color);
      if (selected) {
         Gui.drawRect(this.x - 1, this.y + 10, this.x + this.textWidth + 1, this.y + 11, ColorUtils.ACCENT);
      } else if (hovered) {
         Gui.drawRect(this.x - 1, this.y + 10, this.x + this.textWidth + 1, this.y + 11, ColorUtils.grayscaleWithAlpha(255, 70));
      }
   }

   private boolean isHovered(int i, int j) {
      return j >= this.y - 2
         && j <= this.y + this.parent.getFontRenderer().FONT_HEIGHT + 3
         && i >= this.x - 3
         && i <= this.x + this.textWidth + 3;
   }

   public void mouseClicked(int i, int j, int k) {
      if (k == 0 && !this.parent.isBusy() && this.isHovered(i, j) && !this.isSelected()) {
         this.parent.getAltManager().getStorageManager().setSelectedAddAccountType(this.accountType);
         new GuiButton(0, 0, 0, null).playPressSound(this.parent.mc.getSoundHandler());
         this.parent.refreshAccountTypeControls();
      }
   }
}
