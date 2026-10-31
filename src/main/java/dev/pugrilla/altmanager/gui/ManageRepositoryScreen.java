package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.RepositoryEncryption;
import dev.pugrilla.altmanager.storage.RepositoryFileCodec;
import dev.pugrilla.altmanager.util.AltManagerUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import dev.pugrilla.jnafilechooser.api.WindowsFileChooser;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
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
      this.fontRendererObj = Ui.font();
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

      this.buttonList.clear();
      this.buttonList.add(this.cancelButton = UiPage.backButton(1, this));
      this.buttonList.add(this.confirmButton = new UiButton(0, 0, 0, 150, 20, "Save changes").primary());
      this.buttonList.add(this.lockButton = new UiRow(5, "Lock now", "Hide the accounts until the password is entered").withIcon(Ui.Icon.LOCK).withAction("Lock"));
      this.buttonList.add(this.removePasswordButton = new UiRow(6, "Remove password", "Store this repository without encryption").withIcon(Ui.Icon.UNLOCK).withAction("Remove"));
      this.buttonList.add(this.exportButton = new UiRow(4, "Export", "Save the accounts to a file").withIcon(Ui.Icon.ARROW_RIGHT).withAction("Export"));
      this.buttonList.add(this.clearAllButton = new UiRow(3, "Clear accounts", "").withIcon(Ui.Icon.CLOSE).withAction("Clear").destructive());
      this.buttonList.add(this.deleteButton = new UiRow(2, "Delete repository", "Remove it and every account in it").withIcon(Ui.Icon.TRASH).withAction("Delete").destructive());
      this.layout();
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
      int count = this.repository.getAccountCount();
      ((UiRow)this.clearAllButton).setDescription("Remove " + (count == 1 ? "the only account" : "all " + count + " accounts") + ", keep the repository");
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
         this.mc.displayGuiScreen(new ConfirmScreen((confirmed, id) -> {
            if (confirmed) {
               this.altManager.getStorageManager().deleteRepository(this.repository);
               this.back();
            } else {
               this.mc.displayGuiScreen(this);
            }
         }, "Delete repository " + EnumChatFormatting.GRAY + this.repository.getName() + EnumChatFormatting.RESET + " and its "
            + this.repository.getAccountCount() + " account" + (this.repository.getAccountCount() == 1 ? "" : "s") + "?", "This cannot be undone.", 0));
      } else if (guibutton == this.clearAllButton) {
         this.mc.displayGuiScreen(new ConfirmScreen((confirmed, id) -> {
            if (confirmed) {
               this.repository.deleteAllAccounts();
            }
            this.mc.displayGuiScreen(this);
         }, "Remove all accounts from " + EnumChatFormatting.GRAY + this.repository.getName() + EnumChatFormatting.RESET + "?", "This cannot be undone.", 0));
      } else if (guibutton == this.removePasswordButton) {
         this.mc.displayGuiScreen(new ConfirmScreen((confirmed, id) -> {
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

   private int columnLeft;
   private int columnRight;
   private int sideLeft;
   private int sideRight;
   private int securityTop;
   private int dataTop;

   private void layout() {
      int left = UiPage.left(this, 780);
      int width = UiPage.width(this, 780);
      boolean twoColumns = width >= 540;
      int top = UiPage.CONTENT_TOP;
      this.columnLeft = left;
      this.columnRight = twoColumns ? left + (width - 10) / 2 : left + width;
      this.sideLeft = twoColumns ? this.columnRight + 10 : left;
      this.sideRight = left + width;
      for (GuiTextField field : new GuiTextField[]{this.nameField, this.passwordField}) {
         field.xPosition = this.columnLeft + 14;
         field.width = this.columnRight - this.columnLeft - 28;
         field.height = 20;
      }
      this.nameField.yPosition = top + 54;
      this.passwordField.yPosition = top + 98;
      this.confirmButton.xPosition = this.columnRight - 14 - this.confirmButton.width;
      this.confirmButton.yPosition = top + 140;
      this.securityTop = twoColumns ? top : top + 180;
      UiPage.stack(java.util.Arrays.asList(this.lockButton, this.removePasswordButton), this.sideLeft, this.sideRight, this.securityTop + UiPage.CARD_TITLE);
      this.dataTop = this.securityTop + UiPage.cardHeight(false, 2) + 10;
      UiPage.stack(java.util.Arrays.asList(this.exportButton, this.clearAllButton, this.deleteButton), this.sideLeft, this.sideRight, this.dataTop + UiPage.CARD_TITLE);
   }

   public void drawScreen(int i, int j, float f) {
      UiPage.chrome(this, "Repositories", this.originalName);
      int top = UiPage.CONTENT_TOP;
      boolean encrypted = this.repository.getEncryption().isEnabled();
      String state = encrypted ? (this.isUnlocked() ? "Encrypted and unlocked" : "Encrypted and locked") : "Not password protected";
      UiPage.card(this.columnLeft, top, this.columnRight, top + 174, "General", state);
      UiPage.label("Name", this.columnLeft + 14, this.nameField.yPosition - 12);
      Ui.textRight(this.nameField.getText().length() + "/32", this.columnRight - 14, this.nameField.yPosition - 12, Ui.DIM);
      Ui.field(this.nameField, "Repository name");
      UiPage.label(encrypted ? "New password" : "Password", this.columnLeft + 14, this.passwordField.yPosition - 12);
      Ui.textRight(this.isUnlocked() ? "optional" : "unlock first", this.columnRight - 14, this.passwordField.yPosition - 12, Ui.DIM);
      Ui.field(this.passwordField, encrypted ? "Keep the current password" : "Leave empty for no encryption", true);
      UiPage.card(this.sideLeft, this.securityTop, this.sideRight, this.securityTop + UiPage.cardHeight(false, 2), "Security", null);
      UiPage.card(this.sideLeft, this.dataTop, this.sideRight, this.dataTop + UiPage.cardHeight(false, 3), "Data", null);
      super.drawScreen(i, j, f);
      this.statusRenderer.drawFooter(this.width / 2, this.height - 24, this.width - 40);
   }
}
