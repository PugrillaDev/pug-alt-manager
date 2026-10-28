package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.RepositoryEncryption;
import dev.pugrilla.altmanager.storage.RepositoryFileCodec;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import dev.pugrilla.jnafilechooser.api.WindowsFileChooser;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class ManageRepositoryScreen extends GuiScreen {
   private final GuiScreen previousScreen;
   private final AltManager altManager;
   private final AccountRepository repository;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private String originalName;
   private GuiTextField nameField;
   private GuiTextField passwordField;
   private GuiButton deleteButton;
   private GuiButton clearAllButton;
   private GuiButton exportButton;
   private GuiButton lockButton;
   private GuiButton removePasswordButton;
   private GuiButton confirmButton;
   private GuiButton cancelButton;

   public ManageRepositoryScreen(GuiScreen guiscreen, AltManager altmanager, AccountRepository AccountRepository) {
      this.previousScreen = guiscreen;
      this.altManager = altmanager;
      this.repository = Objects.requireNonNull(AccountRepository);
   }

   public void initGui() {
      if (this.nameField == null) {
         this.nameField = new GuiTextField(0, this.fontRendererObj, 0, 50, 200, 20);
         this.nameField.setMaxStringLength(32);
         this.nameField.setText(this.originalName = this.repository.getName());
         this.nameField.setFocused(true);
      }
      if (this.passwordField == null) {
         this.passwordField = new GuiTextField(1, this.fontRendererObj, 0, 90, 200, 20);
         this.passwordField.setMaxStringLength(128);
      }

      int center = this.width / 2;
      this.nameField.xPosition = center - 100;
      this.passwordField.xPosition = center - 100;
      this.buttonList.clear();
      int row = this.passwordField.yPosition + 28;
      String shortName = AltManagerUtils.truncate(this.repository.getName(), 8, true);
      this.buttonList.add(this.lockButton = new GuiButton(5, center - 100, row, 98, 20, "Lock now"));
      this.buttonList.add(this.removePasswordButton = new GuiButton(6, center + 2, row, 98, 20, "Remove password"));
      this.buttonList.add(this.exportButton = new GuiButton(4, center - 100, row + 24, 98, 20, "Export..."));
      this.buttonList.add(this.clearAllButton = new GuiButton(3, center + 2, row + 24, 98, 20, EnumChatFormatting.RED + "Clear accounts"));
      this.buttonList.add(this.deleteButton = new GuiButton(2, center - 100, row + 48, 200, 20, EnumChatFormatting.RED + "Delete " + EnumChatFormatting.GRAY + shortName));
      this.buttonList.add(this.confirmButton = new GuiButton(0, center - 100, this.height - 52, 200, 20, "Save changes"));
      this.buttonList.add(this.cancelButton = new GuiButton(1, center - 100, this.height - 28, 200, 20, "Back"));
      this.setButtonEnabled();
   }

   public void updateScreen() {
      this.setButtonEnabled();
      this.nameField.updateCursorCounter();
      this.passwordField.updateCursorCounter();
   }

   private boolean isUnlocked() {
      return this.repository.getEncryption().isDecrypted();
   }

   private boolean hasNameChange() {
      String name = this.nameField.getText();
      return AltManagerUtils.isValidRepositoryName(name) && !this.originalName.equals(name);
   }

   private boolean hasPasswordChange() {
      return this.isUnlocked() && !this.passwordField.getText().isEmpty();
   }

   private void setButtonEnabled() {
      boolean unlocked = this.isUnlocked();
      boolean encrypted = this.repository.getEncryption().isEnabled();
      this.clearAllButton.enabled = unlocked && this.repository.getAccountCount() != 0;
      this.clearAllButton.displayString = EnumChatFormatting.RED + "Clear accounts" + EnumChatFormatting.GRAY + " (" + this.repository.getAccountCount() + ")";
      this.exportButton.enabled = unlocked || !encrypted;
      this.lockButton.enabled = encrypted && unlocked;
      this.removePasswordButton.enabled = encrypted && unlocked;
      this.passwordField.setEnabled(unlocked);
      this.confirmButton.enabled = this.hasNameChange() || this.hasPasswordChange();
      this.confirmButton.displayString = this.hasPasswordChange() ? (encrypted ? "Save and change password" : "Save and set password") : "Save changes";
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      this.nameField.mouseClicked(i, j, k);
      this.passwordField.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == Keyboard.KEY_TAB) {
         boolean nameFocused = this.nameField.isFocused();
         this.nameField.setFocused(!nameFocused);
         this.passwordField.setFocused(nameFocused && this.isUnlocked());
         return;
      }
      if (this.nameField.textboxKeyTyped(c0, i) || this.passwordField.textboxKeyTyped(c0, i)) {
         this.setButtonEnabled();
      } else if (i == Keyboard.KEY_RETURN && this.confirmButton.enabled) {
         this.saveChanges();
      } else if (i == Keyboard.KEY_ESCAPE) {
         this.back();
      }
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.confirmButton) {
         this.saveChanges();
      } else if (guibutton == this.cancelButton) {
         this.back();
      } else if (guibutton == this.deleteButton) {
         this.mc.displayGuiScreen(new GuiYesNo((confirmed, id) -> {
            if (confirmed) {
               this.altManager.getStorageManager().deleteRepository(this.repository);
               this.back();
            } else {
               this.mc.displayGuiScreen(this);
            }
         }, "Delete repository " + EnumChatFormatting.GRAY + this.repository.getName() + EnumChatFormatting.RESET + " and its "
            + this.repository.getAccountCount() + " account" + (this.repository.getAccountCount() == 1 ? "" : "s") + "?", "This cannot be undone.", 0));
      } else if (guibutton == this.clearAllButton) {
         this.mc.displayGuiScreen(new GuiYesNo((confirmed, id) -> {
            if (confirmed) {
               this.repository.deleteAllAccounts();
            }
            this.mc.displayGuiScreen(this);
         }, "Remove all accounts from " + EnumChatFormatting.GRAY + this.repository.getName() + EnumChatFormatting.RESET + "?", "This cannot be undone.", 0));
      } else if (guibutton == this.removePasswordButton) {
         this.mc.displayGuiScreen(new GuiYesNo((confirmed, id) -> {
            if (confirmed) {
               this.applyEncryption(new RepositoryEncryption(false), "Password removed. The repository is now stored unencrypted.");
            }
            this.mc.displayGuiScreen(this);
         }, "Remove the password from " + EnumChatFormatting.GRAY + this.repository.getName() + EnumChatFormatting.RESET + "?",
            "Account secrets will be saved unencrypted on this computer.", 0));
      } else if (guibutton == this.lockButton) {
         try {
            this.repository.lock();
            this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Repository locked.", 3000);
         } catch (IOException failure) {
            this.altManager.getLogger().error("Locking repository failed", failure);
            this.statusRenderer.setStatus("Locking failed. Check the log for details.", 5000);
         }
      } else if (guibutton == this.exportButton) {
         this.exportRepository();
      }
   }

   private void saveChanges() {
      if (this.hasNameChange()) {
         this.repository.setName(this.nameField.getText());
         this.originalName = this.repository.getName();
         this.altManager.getStorageManager().setAutoSaveRequired();
      }
      if (this.hasPasswordChange()) {
         boolean changed = this.repository.getEncryption().isEnabled();
         this.applyEncryption(new RepositoryEncryption(this.passwordField.getText()), changed ? "Password changed." : "Password set. The repository is now encrypted.");
         this.passwordField.setText("");
      }
      this.back();
   }

   private void applyEncryption(RepositoryEncryption encryption, String successMessage) {
      try {
         this.repository.setEncryption(encryption);
         this.altManager.getStorageManager().setAutoSaveNowIfRequired();
         this.altManager.getMainScreen().setStatus(successMessage);
         this.statusRenderer.setStatus(EnumChatFormatting.GREEN + successMessage, 4000);
      } catch (RuntimeException failure) {
         this.altManager.getLogger().error("Changing repository password failed", failure);
         this.statusRenderer.setStatus("Changing the password failed. Check the log for details.", 5000);
      }
   }

   private void exportRepository() {
      this.altManager.getThreadPool().execute(() -> {
         WindowsFileChooser chooser = new WindowsFileChooser(Objects.requireNonNull(System.getProperty("user.home"), new File("").getAbsolutePath()));
         chooser.setMultiSelectionEnabled(false);
         chooser.setTitle("Export Repository");
         chooser.showSaveDialog(null);
         File[] selectedFiles = chooser.getSelectedFiles();
         if (selectedFiles.length > 0) {
            File destination = selectedFiles[0];
            try {
               Files.write(destination.toPath(), RepositoryFileCodec.exportRepository(this.repository));
               this.mc.addScheduledTask(() -> this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Exported to " + destination.getName() + ".", 4000));
            } catch (Throwable throwable) {
               this.altManager.getLogger().warn("Failed to save account repository {} to {}", new Object[]{this.repository.getName(), destination.getAbsolutePath(), throwable});
               this.mc.addScheduledTask(() -> this.statusRenderer.setStatus("Export failed. Check the log for details.", 5000));
            }
         }
      });
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
   }

   public void drawScreen(int i, int j, float f) {
      this.drawDefaultBackground();
      int center = this.width / 2;
      this.drawCenteredString(this.fontRendererObj, "Manage repository " + EnumChatFormatting.GRAY + this.originalName, center, 9, ColorUtils.TEXT_PRIMARY);
      String state = this.repository.getEncryption().isEnabled()
         ? (this.isUnlocked() ? EnumChatFormatting.GREEN + "Encrypted, unlocked" : EnumChatFormatting.GOLD + "Encrypted, locked")
         : "Not password protected";
      this.drawCenteredString(this.fontRendererObj, state, center, 20, ColorUtils.TEXT_SECONDARY);
      this.statusRenderer.draw(center, 32);
      this.drawString(this.fontRendererObj, "Name " + EnumChatFormatting.DARK_GRAY + "(" + this.nameField.getText().length() + "/32)", center - 100, this.nameField.yPosition - 11, ColorUtils.LABEL);
      this.nameField.drawTextBox();
      String passwordLabel = this.repository.getEncryption().isEnabled() ? "New password" : "Password";
      this.drawString(this.fontRendererObj, this.isUnlocked() ? passwordLabel + EnumChatFormatting.DARK_GRAY + " (optional)" : passwordLabel + EnumChatFormatting.DARK_GRAY + " (unlock first)",
         center - 100, this.passwordField.yPosition - 11, ColorUtils.LABEL);
      AltManagerUtils.drawPasswordField(this.passwordField);
      super.drawScreen(i, j, f);
      if (this.lockButton.isMouseOver() && this.lockButton.enabled) {
         this.drawCreativeTabHoveringText("Hides the accounts until the password is entered again.", i, j);
      } else if (this.removePasswordButton.isMouseOver() && this.removePasswordButton.enabled) {
         this.drawCreativeTabHoveringText("Stores this repository without encryption.", i, j);
      }
   }
}
