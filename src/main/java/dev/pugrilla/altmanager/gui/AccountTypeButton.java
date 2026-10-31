package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountType;

import net.minecraft.client.gui.GuiButton;

/** One segment of the sign-in method switcher on the add screen. */
class AccountTypeButton {
   private final AddAccountScreen parent;
   private final AccountType accountType;
   private int x;
   private int y;
   private int width;
   private int height;

   AccountTypeButton(AddAccountScreen parent, int x, int y, AccountType accountType) {
      this.parent = parent;
      this.x = x;
      this.y = y;
      this.accountType = accountType;
   }

   void setBounds(int x, int y, int width, int height) {
      this.x = x;
      this.y = y;
      this.width = width;
      this.height = height;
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

   private Ui.Icon icon() {
      switch (this.accountType) {
         case COOKIE:
            return Ui.Icon.CARD;
         case CREDENTIALS:
            return Ui.Icon.LOCK;
         case BROWSER:
            return Ui.Icon.ARROW_RIGHT;
         default:
            return Ui.Icon.LOGIN;
      }
   }

   public void draw(int mouseX, int mouseY) {
      boolean hovered = this.isHovered(mouseX, mouseY);
      boolean selected = this.isSelected();
      if (selected) {
         Ui.rounded(this.x, this.y, this.x + this.width, this.y + this.height, 4, Ui.SELECTED);
         Ui.outline(this.x, this.y, this.x + this.width, this.y + this.height, 4, 0x55B7A4F4);
      } else if (hovered) {
         Ui.rounded(this.x, this.y, this.x + this.width, this.y + this.height, 4, Ui.HOVER);
      }
      int color = selected ? Ui.TEXT : hovered ? Ui.TEXT : Ui.MUTED;
      String name = this.getName();
      float contentWidth = 13 + Ui.width(name);
      float left = this.x + (this.width - contentWidth) / 2.0F;
      Ui.icon(this.icon(), left, this.y + (this.height - 9) / 2.0F, 9, selected ? Ui.ACCENT : color);
      Ui.text(name, left + 13, this.y + (this.height - 8) / 2.0F, color);
   }

   private boolean isHovered(int mouseX, int mouseY) {
      return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
   }

   public void mouseClicked(int mouseX, int mouseY, int button) {
      if (button == 0 && !this.parent.isBusy() && this.isHovered(mouseX, mouseY) && !this.isSelected()) {
         this.parent.getAltManager().getStorageManager().setSelectedAddAccountType(this.accountType);
         new GuiButton(0, 0, 0, null).playPressSound(this.parent.mc.getSoundHandler());
         this.parent.refreshAccountTypeControls();
      }
   }
}
