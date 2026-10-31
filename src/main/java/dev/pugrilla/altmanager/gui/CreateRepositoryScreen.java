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

   private static final int FORM_WIDTH = 420;

   public void initGui() {
      this.fontRendererObj = Ui.font();
      this.buttonList.clear();
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      int top = UiPage.CONTENT_TOP;
      this.buttonList.add(this.cancelButton = UiPage.backButton(1, this));
      this.buttonList.add(this.createButton = new UiButton(0, right - 14 - 110, top + 156, 110, 20, "Create").primary().icon(Ui.Icon.PLUS));
      if (this.repositoryNameField == null) {
         this.repositoryNameField = new GuiTextField(0, Ui.font(), 0, 0, 200, 20);
         this.repositoryNameField.setMaxStringLength(32);
         this.repositoryNameField.setFocused(true);
      }
      if (this.passwordField == null) {
         this.passwordField = new GuiTextField(0, Ui.font(), 0, 0, 200, 20);
         this.passwordField.setMaxStringLength(128);
      }
      for (GuiTextField field : new GuiTextField[]{this.repositoryNameField, this.passwordField}) {
         field.xPosition = left + 14;
         field.width = right - left - 28;
      }
      this.repositoryNameField.yPosition = top + 58;
      this.passwordField.yPosition = top + 104;
      this.checkEnabled();
   }

   public void drawScreen(int i, int j, float f) {
      UiPage.chrome(this, null, "New repository");
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      int top = UiPage.CONTENT_TOP;
      UiPage.card(left, top, right, top + 190, "Repository details", "A repository is a named group of accounts, like a folder.");
      UiPage.label("Name", left + 14, this.repositoryNameField.yPosition - 12);
      Ui.textRight(this.repositoryNameField.getText().length() + "/" + this.repositoryNameField.getMaxStringLength(), right - 14, this.repositoryNameField.yPosition - 12, Ui.DIM);
      Ui.field(this.repositoryNameField, "Main, Alts, Ranked...");
      UiPage.label("Password", left + 14, this.passwordField.yPosition - 12);
      Ui.textRight("optional", right - 14, this.passwordField.yPosition - 12, Ui.DIM);
      Ui.field(this.passwordField, "Leave empty for no encryption", true);
      Ui.icon(Ui.Icon.LOCK, left + 14, this.passwordField.yPosition + 27, 9, Ui.DIM);
      Ui.text(Ui.fit("Encrypts the accounts. You will need it to open them.", right - left - 160), left + 27, this.passwordField.yPosition + 28, Ui.DIM);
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
