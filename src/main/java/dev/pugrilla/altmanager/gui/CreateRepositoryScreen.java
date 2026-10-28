package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.RepositoryEncryption;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class CreateRepositoryScreen extends GuiScreen {
   private final GuiScreen previousScreen;
   private final StorageManager storageManager;
   private final AltManager altManager;
   private GuiTextField repositoryNameField;
   private GuiTextField passwordField;
   private GuiButton createButton;
   private GuiButton cancelButton;

   public CreateRepositoryScreen(GuiScreen guiscreen, AltManager altmanager) {
      this.previousScreen = guiscreen;
      this.storageManager = altmanager.getStorageManager();
      this.altManager = altmanager;
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == Keyboard.KEY_TAB) {
         boolean nameFocused = this.repositoryNameField.isFocused();
         this.repositoryNameField.setFocused(!nameFocused);
         this.passwordField.setFocused(nameFocused);
         return;
      }
      if (this.repositoryNameField.textboxKeyTyped(c0, i) || this.passwordField.textboxKeyTyped(c0, i)) {
         this.checkEnabled();
      } else if (i == Keyboard.KEY_RETURN && this.createButton.enabled) {
         this.createRepository();
      } else if (i == Keyboard.KEY_ESCAPE) {
         this.back();
      }
   }

   private void checkEnabled() {
      this.createButton.enabled = AltManagerUtils.isValidRepositoryName(this.repositoryNameField.getText());
   }

   public void initGui() {
      this.buttonList.clear();
      this.buttonList.add(this.createButton = new GuiButton(0, this.width / 2 - 100, this.height / 4 + 96, "Create"));
      this.buttonList.add(this.cancelButton = new GuiButton(1, this.width / 2 - 100, this.height / 4 + 120, "Cancel"));
      if (this.repositoryNameField == null) {
         this.repositoryNameField = new GuiTextField(0, this.fontRendererObj, 0, 60, 200, 20);
         this.repositoryNameField.setMaxStringLength(32);
         this.repositoryNameField.setFocused(true);
      }

      this.repositoryNameField.xPosition = this.width / 2 - 100;
      if (this.passwordField == null) {
         this.passwordField = new GuiTextField(0, this.fontRendererObj, 0, this.repositoryNameField.yPosition + 40, 200, 20);
         this.passwordField.setMaxStringLength(128);
      }

      this.passwordField.xPosition = this.width / 2 - 100;
      this.checkEnabled();
   }

   public void drawScreen(int i, int j, float f) {
      this.drawDefaultBackground();
      this.drawCenteredString(this.fontRendererObj, "Create a new repository", this.width / 2, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, "A repository is a named group of accounts.", this.width / 2, 20, ColorUtils.TEXT_SECONDARY);
      this.drawString(
         this.fontRendererObj,
         "Name " + EnumChatFormatting.DARK_GRAY + "(" + this.repositoryNameField.getText().length() + "/" + this.repositoryNameField.getMaxStringLength() + ")",
         this.width / 2 - 100,
         this.repositoryNameField.yPosition - 11,
         ColorUtils.LABEL
      );
      this.repositoryNameField.drawTextBox();
      this.drawString(
         this.fontRendererObj,
         "Password " + EnumChatFormatting.DARK_GRAY + "(optional, encrypts the repository)",
         this.width / 2 - 100,
         this.passwordField.yPosition - 11,
         ColorUtils.LABEL
      );
      AltManagerUtils.drawPasswordField(this.passwordField);
      super.drawScreen(i, j, f);
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.cancelButton) {
         this.back();
      } else if (guibutton == this.createButton) {
         this.createRepository();
      }
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      this.repositoryNameField.mouseClicked(i, j, k);
      this.passwordField.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   public void updateScreen() {
      this.repositoryNameField.updateCursorCounter();
      this.passwordField.updateCursorCounter();
   }

   private void createRepository() {
      String s = this.repositoryNameField.getText();
      AccountRepository AccountRepository = new AccountRepository(s, this.altManager, System.currentTimeMillis(), this.createEncryptionHandler());
      this.storageManager.createRepository(AccountRepository);
      this.altManager.getStorageManager().setSelectedRepository(AccountRepository);
      this.back();
   }

   private RepositoryEncryption createEncryptionHandler() {
      String s = this.passwordField.getText();
      return s.isEmpty() ? new RepositoryEncryption(false) : new RepositoryEncryption(s);
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
   }
}
