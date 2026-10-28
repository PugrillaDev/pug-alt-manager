package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class AltManagerScreen extends GuiScreen {
   private static final int LIST_TOP = 32;
   private static final int LIST_BOTTOM_MARGIN = 78;
   private final StorageManager storageManager;
   private final AltManager altManager;
   private AccountListWidget accountList;
   private GuiButton cancelButton;
   private GuiButton loginButton;
   private GuiButton viewButton;
   private GuiButton addButton;
   private GuiButton createRepositoryButton;
   private GuiButton switchRepositoryButton;
   private GuiButton manageRepositoryButton;
   private GuiButton preferencesButton;
   private GuiButton lockButton;
   private GuiButton moveSelectedButton;
   private GuiButton deleteSelectedButton;
   private GuiButton multiplayerButton;
   private GuiButton unlockButton;
   private GuiButton sortButton;
   private GuiTextField passwordField;
   private GuiTextField searchField;
   private AccountRepository previousRepository;
   private String rowStatusTooltip;
   private boolean scrollToTopOnInit = true;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final List<AbstractAccount> multiSelectionAccounts = new ArrayList<>();
   private AbstractAccount selectionAnchor;

   public AltManagerScreen(StorageManager StorageManager, AltManager altmanager) {
      this.storageManager = StorageManager;
      this.altManager = altmanager;
   }

   /** Called right before the screen is opened from another menu, so the list starts at the top. */
   public void prepareOpen() {
      this.scrollToTopOnInit = true;
   }

   /** Opens a child screen and keeps the list position for when it returns here. */
   public void openChild(GuiScreen child) {
      this.scrollToTopOnInit = false;
      this.mc.displayGuiScreen(child);
   }

   public void initGui() {
      if (this.accountList == null) {
         this.accountList = new AccountListWidget(this.mc, this.width, this.height, this.altManager.getStorageManager());
      }

      this.invalidateAllViewingLists();
      this.resetButtons();
      if (this.scrollToTopOnInit) {
         this.accountList.scrollToTop();
      }
      this.scrollToTopOnInit = false;
      this.previousRepository = this.getSelectedRepository();
      if (this.passwordField.getVisible() && !this.searchField.isFocused()) {
         this.passwordField.setFocused(true);
      }
   }

   public void onGuiClosed() {
      this.multiSelectionAccounts.clear();
      this.selectionAnchor = null;
   }

   public List<AbstractAccount> getMultiSelectionAccounts() {
      return this.multiSelectionAccounts;
   }

   public AbstractAccount getSelectionAnchor() {
      return this.selectionAnchor;
   }

   public void setSelectionAnchor(AbstractAccount account) {
      this.selectionAnchor = account;
   }

   private void resetButtons() {
      this.buttonList.clear();
      int center = this.width / 2;
      int bottomRow = this.height - 28;
      int upperRow = this.height - 52;
      this.buttonList.add(this.loginButton = new GuiButton(7, center - 154, bottomRow, 70, 20, "Login"));
      this.buttonList.add(this.viewButton = new GuiButton(8, center - 74, bottomRow, 70, 20, "View"));
      this.buttonList.add(this.addButton = new GuiButton(2, center + 4, bottomRow, 70, 20, "Add"));
      this.buttonList.add(this.cancelButton = new GuiButton(0, center + 80, bottomRow, 75, 20, "Back"));
      this.buttonList.add(this.manageRepositoryButton = new GuiButton(1, center - 154, upperRow, 110, 20, "Manage repository"));
      this.buttonList.add(this.switchRepositoryButton = new GuiButton(6, center - 40, upperRow, 80, 20, ""));
      this.buttonList.add(this.createRepositoryButton = new GuiButton(4, center + 44, upperRow, 110, 20, ""));
      if (this.passwordField == null) {
         this.passwordField = new GuiTextField(0, this.fontRendererObj, 0, 0, 200, 20);
         this.passwordField.setMaxStringLength(128);
      }

      if (this.searchField == null) {
         this.searchField = new GuiTextField(1, this.fontRendererObj, 0, 0, 110, 20);
         this.searchField.setMaxStringLength(32);
         this.searchField.setFocused(false);
         this.searchField.setText(this.altManager.getStorageManager().getSearchTerm());
      }

      this.buttonList.add(this.unlockButton = new GuiButton(11, center - 55, 86, 110, 20, "Unlock"));
      this.passwordField.xPosition = center - 100;
      this.passwordField.yPosition = this.unlockButton.yPosition - 25;
      this.searchField.xPosition = this.width - 4 - this.searchField.width;
      this.searchField.yPosition = 4;
      this.buttonList.add(this.preferencesButton = new GuiButton(9, 3, 4, 90, 20, "Preferences"));
      this.buttonList.add(this.lockButton = new GuiButton(15, 96, 4, 50, 20, "Lock"));
      this.buttonList.add(this.deleteSelectedButton = new GuiButton(13, 3, 4, 60, 20, EnumChatFormatting.RED + "Delete"));
      this.buttonList.add(this.moveSelectedButton = new GuiButton(14, 66, 4, 50, 20, "Move"));
      this.buttonList.add(this.multiplayerButton = new GuiButton(10, this.width - 108, bottomRow, 100, 20, I18n.format("menu.multiplayer", new Object[0])));
      this.buttonList.add(this.sortButton = new GuiButton(12, 8, bottomRow, 130, 20, ""));
      this.accountList.setDimensions(this.width, this.height, LIST_TOP, this.height - LIST_BOTTOM_MARGIN);
      this.setButtonText();
      this.setButtonEnabledStatus();
   }

   private void setButtonText() {
      this.createRepositoryButton.displayString = (this.storageManager.getRepositoryCount() == 0 ? EnumChatFormatting.UNDERLINE : "") + "Create repository";
      this.switchRepositoryButton.displayString = String.format("Switch %s(%d)", EnumChatFormatting.GRAY, this.storageManager.getRepositoryCount());
      AccountRepository repository = this.getSelectedRepository();
      boolean locked = repository != null && !repository.getEncryption().isDecrypted();
      this.passwordField.setVisible(locked);
      this.unlockButton.visible = locked;
      if (locked) {
         this.unlockButton.enabled = !this.passwordField.getText().isEmpty();
      }

      this.searchField.setVisible(!locked && repository != null);
      this.sortButton.displayString = "Sort: " + EnumChatFormatting.GRAY + this.altManager.getStorageManager().getAccountSortMode().getName();
      boolean multi = this.hasMultiSelection();
      this.preferencesButton.visible = !multi;
      this.lockButton.visible = !multi && repository != null && repository.getEncryption().isEnabled() && repository.getEncryption().isDecrypted();
      this.moveSelectedButton.visible = multi;
      this.deleteSelectedButton.visible = multi;
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.createRepositoryButton) {
         this.openChild(new CreateRepositoryScreen(this, this.altManager));
      } else if (guibutton == this.switchRepositoryButton) {
         this.openChild(new SelectRepositoryScreen(this, this.altManager, null));
      } else if (guibutton == this.manageRepositoryButton) {
         this.openChild(new ManageRepositoryScreen(this, this.altManager, this.getSelectedRepository()));
      } else if (guibutton == this.cancelButton) {
         this.back();
      } else if (guibutton == this.deleteSelectedButton) {
         this.confirmDeleteSelection();
      } else if (guibutton == this.moveSelectedButton) {
         this.moveSelection();
      } else if (guibutton == this.addButton) {
         this.openChild(new AddAccountScreen(this.altManager, this, this.getSelectedRepository()));
      } else if (guibutton == this.loginButton) {
         this.loginSelectedAccount();
      } else if (guibutton == this.viewButton) {
         AbstractAccount account = this.storageManager.getSelectedAccount();
         if (account != null) {
            this.openChild(new ViewAccountScreen(this.altManager, this, account));
         }
      } else if (guibutton == this.preferencesButton) {
         this.openChild(new PreferencesScreen(this.altManager, this));
      } else if (guibutton == this.lockButton) {
         this.lockSelectedRepository();
      } else if (guibutton == this.multiplayerButton) {
         this.openChild(new GuiMultiplayer(this));
      } else if (guibutton == this.unlockButton) {
         this.unlockSelectedRepository();
      } else if (guibutton == this.sortButton) {
         this.altManager.getStorageManager().setAccountSortMode(this.altManager.getStorageManager().getAccountSortMode().next());
         this.invalidateAllViewingLists();
         this.clearMultiSelection();
      }
   }

   private void loginSelectedAccount() {
      AccountRepository repository = this.getSelectedRepository();
      AbstractAccount account = repository == null ? null : repository.getSelectedAccount();
      if (account != null && repository.getEncryption().isDecrypted() && !this.altManager.getSessionController().isSwitching(account)) {
         account.setMinecraftSessionAndRefreshIfNeeded();
      }
   }

   private void unlockSelectedRepository() {
      AccountRepository repository = this.getSelectedRepository();
      if (repository == null || repository.getEncryption().isDecrypted()) {
         return;
      }
      String password = this.passwordField.getText();
      if (password.isEmpty()) {
         return;
      }
      if (!repository.getEncryption().tryDecryptWithPassword(password)) {
         this.statusRenderer.setStatus("Repository password is incorrect.", 3000);
      } else {
         try {
            for (AbstractAccount account : repository.getAccountList()) {
               account.decryptIfWaitingPassword();
            }

            repository.invalidateViewingAccountList();
            this.altManager.getStorageManager().setAutoSaveRequired();
            this.accountList.scrollToTop();
         } catch (Throwable throwable) {
            repository.getEncryption().lock();
            this.altManager.getLogger().error("Decrypting repository failed", throwable);
            this.statusRenderer.setStatus("Decrypting the repository failed. Check the log for details.", 10000);
         }
      }

      this.passwordField.setText("");
   }

   private void lockSelectedRepository() {
      AccountRepository repository = this.getSelectedRepository();
      if (repository == null || !repository.getEncryption().isEnabled() || !repository.getEncryption().isDecrypted()) {
         return;
      }
      try {
         repository.lock();
         this.clearMultiSelection();
         this.passwordField.setText("");
         this.passwordField.setFocused(true);
         this.statusRenderer.setStatus("Repository " + repository.getName() + " locked.", 3000);
      } catch (IOException failure) {
         this.altManager.getLogger().error("Locking repository failed", failure);
         this.statusRenderer.setStatus("Locking the repository failed. Check the log for details.", 5000);
      }
   }

   private void confirmDeleteSelection() {
      List<AbstractAccount> targets = new ArrayList<>(this.getSelectionOrHighlighted());
      if (targets.isEmpty()) {
         return;
      }
      String subject = targets.size() == 1
         ? "account " + EnumChatFormatting.GRAY + targets.get(0).getUsername() + EnumChatFormatting.RESET
         : EnumChatFormatting.GRAY + String.valueOf(targets.size()) + EnumChatFormatting.RESET + " accounts";
      this.openChild(new GuiYesNo((confirmed, id) -> {
         if (confirmed) {
            for (AbstractAccount account : targets) {
               AccountRepository owner = account.getRepository();
               if (owner != null) {
                  owner.deleteAccount(account);
               }
            }
            this.clearMultiSelection();
            this.setStatus("Deleted " + targets.size() + " account" + (targets.size() == 1 ? "" : "s") + ".");
         }
         this.openChild(this);
      }, "Delete " + subject + "?", "This cannot be undone.", 0));
   }

   private void moveSelection() {
      AbstractAccount[] accountsToMove = this.getSelectionOrHighlighted().toArray(new AbstractAccount[0]);
      if (accountsToMove.length == 0) {
         return;
      }
      String title = "Move " + accountsToMove.length + " account" + (accountsToMove.length == 1 ? "" : "s") + " to";
      this.openChild(new SelectRepositoryScreen(this, this.altManager, title, targetRepository -> {
         if (targetRepository == null || !targetRepository.getEncryption().isDecrypted()) {
            return;
         }
         int moved = 0;
         for (AbstractAccount account : accountsToMove) {
            AccountRepository owner = account.getRepository();
            if (owner != null && owner != targetRepository) {
               owner.deleteAccount(account);
               targetRepository.addAccount(account);
               moved++;
            }
         }
         if (moved > 0) {
            this.setStatus("Moved " + moved + " account" + (moved == 1 ? "" : "s") + " to " + targetRepository.getName() + ".");
         }
      }));
      this.clearMultiSelection();
   }

   private List<AbstractAccount> getSelectionOrHighlighted() {
      if (!this.multiSelectionAccounts.isEmpty()) {
         return this.multiSelectionAccounts;
      }
      List<AbstractAccount> single = new ArrayList<>(1);
      AccountRepository repository = this.getSelectedRepository();
      if (repository != null && repository.getEncryption().isDecrypted() && repository.getSelectedAccount() != null) {
         single.add(repository.getSelectedAccount());
      }
      return single;
   }

   public void invalidateAllViewingLists() {
      for (AccountRepository AccountRepository : this.altManager.getStorageManager().getRepositories()) {
         AccountRepository.invalidateViewingAccountList();
      }
   }

   private void back() {
      this.mc.displayGuiScreen(new GuiMainMenu());
      this.altManager.getStorageManager().setAutoSaveNowIfRequired();
   }

   private void setButtonEnabledStatus() {
      AccountRepository repository = this.getSelectedRepository();
      boolean unlocked = repository != null && repository.getEncryption().isDecrypted();
      AbstractAccount account = this.storageManager.getSelectedAccount();
      boolean switching = account != null && this.altManager.getSessionController().isSwitching(account);
      this.loginButton.enabled = unlocked && account != null && !switching;
      this.loginButton.displayString = switching ? "Working..." : "Login";
      this.viewButton.enabled = unlocked && account != null;
      this.addButton.enabled = unlocked;
      this.manageRepositoryButton.enabled = repository != null;
      this.multiplayerButton.visible = this.altManager.getStorageManager().isMultiplayerButtonVisible()
         && this.multiplayerButton.xPosition > this.cancelButton.xPosition + this.cancelButton.width + 4;
      this.sortButton.visible = this.sortButton.xPosition + this.sortButton.width < this.loginButton.xPosition - 4 && unlocked;
   }

   public void drawAccountManagerHeader(String title, int screenWidth) {
      this.drawCenteredString(this.fontRendererObj, title, screenWidth / 2, 9, ColorUtils.TEXT_PRIMARY);
      String subtitle;
      AccountRepository repository = this.getSelectedRepository();
      if (repository == null) {
         subtitle = EnumChatFormatting.RED + "No repository selected";
      } else {
         int total = repository.getAccountCount();
         int shown = repository.getEncryption().isDecrypted() ? repository.getViewingAccountList().size() : total;
         String count = shown == total ? String.valueOf(total) : shown + "/" + total;
         subtitle = repository.getName() + EnumChatFormatting.GRAY + " (" + count + ")";
      }
      this.drawCenteredString(this.fontRendererObj, subtitle, screenWidth / 2, 20, ColorUtils.TEXT_SECONDARY);
   }

   public int drawSmallStringWithShadow(String s, float f, float f1, int i) {
      GlStateManager.pushMatrix();
      GlStateManager.scale(0.5F, 0.5F, 0.5F);
      int j = net.minecraft.client.Minecraft.getMinecraft().fontRendererObj.drawStringWithShadow(s, f * 2.0F, f1 * 2.0F, i);
      GlStateManager.popMatrix();
      return j;
   }

   private void drawMultiSelection() {
      String text = "Selected " + EnumChatFormatting.WHITE + this.multiSelectionAccounts.size() + EnumChatFormatting.RESET
         + " account" + (this.multiSelectionAccounts.size() == 1 ? "" : "s") + EnumChatFormatting.DARK_GRAY + "  (Esc clears)";
      this.drawSmallStringWithShadow(text, 4.0F, 26.0F, ColorUtils.TEXT_SECONDARY);
   }

   private boolean hasMultiSelection() {
      return !this.multiSelectionAccounts.isEmpty();
   }

   private void clearMultiSelection() {
      this.multiSelectionAccounts.clear();
   }

   public void addToMultiSelection(AbstractAccount AbstractAccount) {
      if (!this.getMultiSelectionAccounts().contains(AbstractAccount)) {
         this.getMultiSelectionAccounts().add(AbstractAccount);
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawDefaultBackground();
      this.rowStatusTooltip = null;
      this.accountList.drawScreen(mouseX, mouseY, partialTicks);
      this.drawAccountManagerHeader("Pug Alt Manager", this.width);
      this.statusRenderer.drawFooter(this.width / 2, this.height - 70, this.width - 16);
      this.drawSearchField();
      AltManagerUtils.drawPasswordField(this.passwordField);
      if (this.hasMultiSelection()) {
         this.drawMultiSelection();
      }

      if (this.passwordField.getVisible()) {
         AccountRepository repository = this.getSelectedRepository();
         if (repository != null) {
            this.drawCenteredString(this.fontRendererObj, "This repository is protected with a password.", this.width / 2, this.passwordField.yPosition - 16, ColorUtils.TEXT_SECONDARY);
         }
      }

      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.rowStatusTooltip != null) {
         this.drawHoveringText(this.fontRendererObj.listFormattedStringToWidth(this.rowStatusTooltip, Math.max(120, this.width / 2)), mouseX, mouseY);
      }
   }

   private void drawSearchField() {
      this.searchField.drawTextBox();
      if (this.searchField.getVisible() && this.searchField.getText().isEmpty() && !this.searchField.isFocused()) {
         this.fontRendererObj.drawStringWithShadow("Search...", this.searchField.xPosition + 4, this.searchField.yPosition + 6, ColorUtils.TEXT_MUTED);
      }
   }

   public void setRowStatusTooltip(String message) {
      this.rowStatusTooltip = message;
   }

   public void updateScreen() {
      this.setButtonText();
      this.setButtonEnabledStatus();
      this.passwordField.updateCursorCounter();
      this.searchField.updateCursorCounter();
      AccountRepository repository = this.getSelectedRepository();
      if (repository != null) {
         repository.setLastAccessed(System.currentTimeMillis());
         if (this.previousRepository != repository) {
            this.accountList.scrollToTop();
            this.previousRepository = repository;
         }
      }
   }

   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      this.accountList.handleMouseInput();
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
      this.accountList.mouseClicked(mouseX, mouseY, button);
      this.passwordField.mouseClicked(mouseX, mouseY, button);
      this.searchField.mouseClicked(mouseX, mouseY, button);
      super.mouseClicked(mouseX, mouseY, button);
   }

   protected void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.accountList.mouseReleased(mouseX, mouseY, state);
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.passwordField.getVisible()) {
         if (keyCode == Keyboard.KEY_RETURN && this.unlockButton.enabled) {
            this.unlockSelectedRepository();
            return;
         }
         if (this.passwordField.textboxKeyTyped(typedChar, keyCode)) {
            return;
         }
         if (keyCode == Keyboard.KEY_ESCAPE) {
            this.back();
            return;
         }
         super.keyTyped(typedChar, keyCode);
         return;
      }

      if (keyCode == Keyboard.KEY_ESCAPE) {
         if (!this.searchField.getText().isEmpty()) {
            this.setSearchTerm("");
         } else if (this.searchField.isFocused()) {
            this.searchField.setFocused(false);
         } else if (this.hasMultiSelection()) {
            this.clearMultiSelection();
         } else {
            this.back();
         }
         return;
      }

      AccountRepository repository = this.getSelectedRepository();
      boolean unlocked = repository != null && repository.getEncryption().isDecrypted();
      if (unlocked && this.handleListShortcut(keyCode, repository)) {
         return;
      }

      if (this.searchField.getVisible() && !this.searchField.isFocused() && typedChar >= '!' && typedChar <= '~') {
         this.searchField.setFocused(true);
      }

      if (repository != null && this.searchField.textboxKeyTyped(typedChar, keyCode)) {
         this.setSearchTerm(this.searchField.getText());
      } else {
         super.keyTyped(typedChar, keyCode);
      }
   }

   /** Keyboard navigation: arrows move the highlight, Enter logs in, Delete removes, Ctrl+A selects everything shown. */
   private boolean handleListShortcut(int keyCode, AccountRepository repository) {
      List<AbstractAccount> view = repository.getViewingAccountList();
      if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
         if (view.isEmpty()) {
            return true;
         }
         int current = view.indexOf(repository.getSelectedAccount());
         int next = keyCode == Keyboard.KEY_UP ? Math.max(0, current - 1) : Math.min(view.size() - 1, current + 1);
         if (current == -1) {
            next = keyCode == Keyboard.KEY_UP ? view.size() - 1 : 0;
         }
         this.clearMultiSelection();
         repository.setSelectedAccount(view.get(next));
         this.selectionAnchor = view.get(next);
         this.accountList.ensureVisible(next);
         return true;
      }
      if (keyCode == Keyboard.KEY_RETURN) {
         this.loginSelectedAccount();
         return true;
      }
      if (keyCode == Keyboard.KEY_DELETE && !this.searchField.isFocused()) {
         this.confirmDeleteSelection();
         return true;
      }
      if (keyCode == Keyboard.KEY_A && isCtrlKeyDown() && !this.searchField.isFocused()) {
         this.clearMultiSelection();
         this.multiSelectionAccounts.addAll(view);
         return true;
      }
      return false;
   }

   private void setSearchTerm(String term) {
      this.searchField.setText(term);
      this.storageManager.setSearchTerm(term);
      this.invalidateAllViewingLists();
      this.clearMultiSelection();
      this.accountList.scrollToTop();
   }

   public AccountRepository getSelectedRepository() {
      return this.storageManager.getSelectedRepository();
   }

   public void setStatus(String message) {
      this.statusRenderer.setStatus(message, 5000);
   }
}
