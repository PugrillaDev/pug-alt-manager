package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.skin.PlayerHeadCache;
import dev.pugrilla.altmanager.storage.StorageManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The manager itself, laid out like the Pugrilla click GUI: a Repositories panel, the Accounts panel, a Details
 * panel for the highlighted account, and a floating dock with the brand mark, search and actions. Narrow windows
 * drop the side panels and move their actions into the dock.
 */
public final class AltManagerScreen extends GuiScreen {
   private static final int MARGIN = 12;
   private static final int GAP = 8;
   private static final int REPOS_WIDTH = 156;
   private static final int DETAILS_WIDTH = 184;
   private static final int DOCK_HEIGHT = 26;
   private static final int REPO_ROW = 24;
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

   // Layout, recomputed whenever the screen size or visible actions change.
   private boolean showRepos;
   private boolean showDetails;
   private int panelTop;
   private int panelBottom;
   private int reposLeft;
   private int reposRight;
   private int accountsLeft;
   private int accountsRight;
   private int detailsLeft;
   private int detailsRight;
   private int dockLeft;
   private int dockRight;
   private int dockTop;
   private int searchLeft;
   private int repoScroll;
   private final SkinViewer detailsViewer = new SkinViewer();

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
      this.fontRendererObj = Ui.font();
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
      this.buttonList.add(this.loginButton = new UiButton(7, 0, 0, 10, 20, "Login").primary().icon(Ui.Icon.LOGIN));
      this.buttonList.add(this.viewButton = new UiButton(8, 0, 0, 10, 18, "Edit"));
      this.buttonList.add(this.moveSelectedButton = new UiButton(14, 0, 0, 10, 18, "Move"));
      this.buttonList.add(this.deleteSelectedButton = new UiButton(13, 0, 0, 10, 18, "Delete").danger());
      this.buttonList.add(this.addButton = new UiButton(2, 0, 0, 10, 18, "Add").ghost().icon(Ui.Icon.PLUS));
      this.buttonList.add(this.preferencesButton = new UiButton(9, 0, 0, 10, 18, "Settings").ghost().icon(Ui.Icon.SLIDERS));
      this.buttonList.add(this.lockButton = new UiButton(15, 0, 0, 10, 18, "Lock").ghost().icon(Ui.Icon.LOCK));
      this.buttonList.add(this.multiplayerButton = new UiButton(10, 0, 0, 10, 18, "Multiplayer").ghost());
      this.buttonList.add(this.switchRepositoryButton = new UiButton(6, 0, 0, 10, 18, "Repositories").ghost().icon(Ui.Icon.FOLDER));
      this.buttonList.add(this.cancelButton = new UiButton(0, 0, 0, 18, 18, "").ghost().icon(Ui.Icon.CLOSE));
      this.buttonList.add(this.manageRepositoryButton = new UiButton(1, 0, 0, 10, 18, "Manage").ghost().icon(Ui.Icon.SLIDERS));
      this.buttonList.add(this.createRepositoryButton = new UiButton(4, 0, 0, 10, 18, "New").ghost().icon(Ui.Icon.PLUS));
      this.buttonList.add(this.sortButton = new UiButton(12, 0, 0, 10, 16, "").ghost().icon(Ui.Icon.SORT));
      this.buttonList.add(this.unlockButton = new UiButton(11, 0, 0, 180, 18, "Unlock").primary().icon(Ui.Icon.UNLOCK));
      if (this.passwordField == null) {
         this.passwordField = new GuiTextField(0, Ui.font(), 0, 0, 180, 18);
         this.passwordField.setMaxStringLength(128);
      }

      if (this.searchField == null) {
         this.searchField = new GuiTextField(1, Ui.font(), 0, 0, 150, 16);
         this.searchField.setMaxStringLength(32);
         this.searchField.setFocused(false);
         this.searchField.setText(this.altManager.getStorageManager().getSearchTerm());
      }
      this.setButtonText();
      this.setButtonEnabledStatus();
      this.layout();
   }

   private void layout() {
      this.showRepos = this.width >= 500;
      this.showDetails = this.width >= 680;
      int contentWidth = Math.min(this.width - MARGIN * 2, 1040);
      int contentLeft = (this.width - contentWidth) / 2;
      int contentRight = contentLeft + contentWidth;
      this.dockTop = this.height - MARGIN - DOCK_HEIGHT;
      this.panelTop = MARGIN;
      this.panelBottom = this.dockTop - 10;
      this.reposLeft = contentLeft;
      this.reposRight = this.showRepos ? contentLeft + REPOS_WIDTH : contentLeft;
      this.detailsRight = contentRight;
      this.detailsLeft = this.showDetails ? contentRight - DETAILS_WIDTH : contentRight;
      this.accountsLeft = this.showRepos ? this.reposRight + GAP : contentLeft;
      this.accountsRight = this.showDetails ? this.detailsLeft - GAP : contentRight;
      this.accountList.setArea(this.accountsLeft + 2, this.panelTop + Ui.PANEL_HEADER + 2, this.accountsRight - 2, this.panelBottom - 4, this.height);

      // Repositories panel footer.
      int half = (REPOS_WIDTH - 20) / 2;
      place(this.createRepositoryButton, this.reposLeft + 8, this.panelBottom - 26, half, 18, this.showRepos);
      place(this.manageRepositoryButton, this.reposLeft + 12 + half, this.panelBottom - 26, half, 18, this.showRepos);
      boolean noRepositories = this.storageManager.getRepositoryCount() == 0;
      if (noRepositories) {
         int center = (this.accountsLeft + this.accountsRight) / 2;
         place(this.createRepositoryButton, center - 70, (this.panelTop + this.panelBottom) / 2 + 6, 140, 20, true);
         ((UiButton)this.createRepositoryButton).style(UiButton.Style.PRIMARY);
         this.createRepositoryButton.displayString = "Create repository";
      } else {
         ((UiButton)this.createRepositoryButton).style(UiButton.Style.GHOST);
         this.createRepositoryButton.displayString = "New";
      }

      // Accounts panel: sort control in the header, unlock form in the body.
      String sortLabel = this.storageManager.getAccountSortMode().getName();
      int sortWidth = (int)Ui.width(sortLabel) + 26;
      place(this.sortButton, this.accountsRight - 6 - sortWidth, this.panelTop + 4, sortWidth, 16, this.sortButton.visible);
      int formCenter = (this.accountsLeft + this.accountsRight) / 2;
      int formTop = (this.panelTop + this.panelBottom) / 2 - 6;
      this.passwordField.xPosition = formCenter - 90;
      this.passwordField.yPosition = formTop;
      place(this.unlockButton, formCenter - 90, formTop + 24, 180, 18, this.unlockButton.visible);

      // Details panel actions.
      int inner = DETAILS_WIDTH - 20;
      int third = (inner - 8) / 3;
      int actionsTop = this.panelBottom - 26;
      boolean multi = this.hasMultiSelection();
      boolean details = this.showDetails && this.detailsAccount() != null;
      place(this.loginButton, this.detailsLeft + 10, actionsTop - 26, inner, 20, details && !multi);
      if (multi) {
         int halfInner = (inner - 4) / 2;
         place(this.moveSelectedButton, this.detailsLeft + 10, actionsTop, halfInner, 18, this.showDetails);
         place(this.deleteSelectedButton, this.detailsLeft + 14 + halfInner, actionsTop, halfInner, 18, this.showDetails);
         this.viewButton.visible = false;
      } else {
         place(this.viewButton, this.detailsLeft + 10, actionsTop, third, 18, details);
         place(this.moveSelectedButton, this.detailsLeft + 14 + third, actionsTop, third, 18, details);
         place(this.deleteSelectedButton, this.detailsLeft + 18 + third * 2, actionsTop, third, 18, details);
      }

      this.layoutDock(multi);
   }

   private void layoutDock(boolean multi) {
      List<GuiButton> dock = new ArrayList<>();
      AccountRepository repository = this.getSelectedRepository();
      boolean unlocked = repository != null && repository.getEncryption().isDecrypted();
      if (!this.showRepos) {
         dock.add(this.switchRepositoryButton);
      }
      if (!this.showDetails && unlocked) {
         dock.add(this.loginButton);
         dock.add(this.viewButton);
         if (multi) {
            dock.add(this.moveSelectedButton);
            dock.add(this.deleteSelectedButton);
         }
      }
      dock.add(this.addButton);
      dock.add(this.preferencesButton);
      if (this.lockButton.visible) {
         dock.add(this.lockButton);
      }
      if (this.altManager.getStorageManager().isMultiplayerButtonVisible()) {
         dock.add(this.multiplayerButton);
      }
      this.switchRepositoryButton.visible = !this.showRepos;
      this.multiplayerButton.visible = this.altManager.getStorageManager().isMultiplayerButtonVisible();

      int searchWidth = this.searchField.getVisible() ? Math.min(160, Math.max(90, this.width / 6)) : 0;
      int width = 8 + 18 + 8 + (searchWidth > 0 ? searchWidth + 8 : 0) + 9;
      for (GuiButton button : dock) {
         button.width = buttonWidth(button);
         width += button.width + 2;
      }
      width += 9 + 18 + 4;
      this.dockLeft = (this.width - width) / 2;
      this.dockRight = this.dockLeft + width;
      int x = this.dockLeft + 8 + 18 + 8;
      this.searchLeft = x;
      int y = this.dockTop + (DOCK_HEIGHT - 16) / 2;
      this.searchField.xPosition = x;
      this.searchField.yPosition = y;
      this.searchField.width = Math.max(1, searchWidth);
      x += searchWidth > 0 ? searchWidth + 8 : 0;
      x += 9;
      for (GuiButton button : dock) {
         button.xPosition = x;
         button.yPosition = this.dockTop + (DOCK_HEIGHT - 18) / 2;
         button.height = 18;
         button.visible = true;
         x += button.width + 2;
      }
      x += 9;
      place(this.cancelButton, x, this.dockTop + (DOCK_HEIGHT - 18) / 2, 18, 18, true);
   }

   private static int buttonWidth(GuiButton button) {
      boolean icon = button instanceof UiButton;
      return (int)Ui.width(button.displayString) + (icon ? 25 : 14);
   }

   private static void place(GuiButton button, int x, int y, int width, int height, boolean visible) {
      button.xPosition = x;
      button.yPosition = y;
      button.width = width;
      button.height = height;
      button.visible = visible;
   }

   private void setButtonText() {
      AccountRepository repository = this.getSelectedRepository();
      boolean locked = repository != null && !repository.getEncryption().isDecrypted();
      this.passwordField.setVisible(locked);
      this.unlockButton.visible = locked;
      if (locked) {
         this.unlockButton.enabled = !this.passwordField.getText().isEmpty();
      }

      this.searchField.setVisible(!locked && repository != null);
      this.sortButton.displayString = this.altManager.getStorageManager().getAccountSortMode().getName();
      boolean multi = this.hasMultiSelection();
      this.lockButton.visible = repository != null && repository.getEncryption().isEnabled() && repository.getEncryption().isDecrypted();
      this.moveSelectedButton.displayString = "Move";
      this.deleteSelectedButton.displayString = multi ? "Delete " + this.multiSelectionAccounts.size() : "Delete";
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
      this.openChild(new ConfirmScreen((confirmed, id) -> {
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
      boolean hasTarget = unlocked && (account != null || this.hasMultiSelection());
      this.loginButton.enabled = unlocked && account != null && !switching;
      this.loginButton.displayString = switching ? "Working..." : "Login";
      this.viewButton.enabled = unlocked && account != null;
      this.moveSelectedButton.enabled = hasTarget && this.storageManager.getRepositoryCount() > 1;
      this.deleteSelectedButton.enabled = hasTarget;
      this.addButton.enabled = unlocked;
      this.manageRepositoryButton.enabled = repository != null;
      this.sortButton.visible = unlocked;
   }

   /** Kept for screens that still draw the classic centered heading. */
   public void drawAccountManagerHeader(String title, int screenWidth) {
      Ui.textCentered(title, screenWidth / 2.0F, 9, Ui.TEXT);
      String subtitle;
      AccountRepository repository = this.getSelectedRepository();
      if (repository == null) {
         subtitle = "No repository selected";
      } else {
         int total = repository.getAccountCount();
         int shown = repository.getEncryption().isDecrypted() ? repository.getViewingAccountList().size() : total;
         subtitle = repository.getName() + " (" + (shown == total ? String.valueOf(total) : shown + "/" + total) + ")";
      }
      Ui.textCentered(subtitle, screenWidth / 2.0F, 20, Ui.DIM);
   }

   public int drawSmallStringWithShadow(String s, float f, float f1, int i) {
      GlStateManager.pushMatrix();
      GlStateManager.scale(0.5F, 0.5F, 0.5F);
      int j = Ui.font().drawString(s, f * 2.0F, f1 * 2.0F, i, false);
      GlStateManager.popMatrix();
      return j;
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

   private AbstractAccount detailsAccount() {
      AccountRepository repository = this.getSelectedRepository();
      if (repository == null || !repository.getEncryption().isDecrypted()) {
         return null;
      }
      return repository.getSelectedAccount();
   }

   // ---------------------------------------------------------------- drawing

   private int lastMouseX;
   private int lastMouseY;

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      this.layout();
      Ui.background(this);
      this.rowStatusTooltip = null;
      if (this.showRepos) {
         this.drawRepositories(mouseX, mouseY);
      }
      this.drawAccounts(mouseX, mouseY, partialTicks);
      if (this.showDetails) {
         this.drawDetails();
      }
      this.drawDock();
      this.statusRenderer.drawFooter((this.accountsLeft + this.accountsRight) / 2, this.panelBottom - 22, this.accountsRight - this.accountsLeft - 20);
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.rowStatusTooltip != null) {
         Ui.tooltip(Ui.font().listFormattedStringToWidth(this.rowStatusTooltip, Math.max(120, this.width / 3)), mouseX, mouseY, this.width, this.height);
      }
   }

   private void drawRepositories(int mouseX, int mouseY) {
      List<AccountRepository> repositories = this.storageManager.getRepositories();
      Ui.panel(this.reposLeft, this.panelTop, this.reposRight, this.panelBottom);
      Ui.panelHeader(this.reposLeft, this.panelTop, this.reposRight, Ui.Icon.FOLDER, "Repositories", String.valueOf(repositories.size()));
      Ui.separator(this.reposLeft + 8, this.reposRight - 8, this.panelBottom - 33);
      int top = this.repoListTop();
      int bottom = this.repoListBottom();
      this.repoScroll = Math.max(0, Math.min(this.repoScroll, Math.max(0, repositories.size() * REPO_ROW - (bottom - top))));
      if (repositories.isEmpty()) {
         Ui.text("No repositories yet", this.reposLeft + 12, top + 6, Ui.DIM);
         return;
      }
      Ui.scissor(this.reposLeft, top, this.reposRight, bottom);
      AccountRepository selected = this.getSelectedRepository();
      int hovered = this.repoIndexAt(mouseX, mouseY);
      for (int i = 0; i < repositories.size(); i++) {
         AccountRepository repository = repositories.get(i);
         float y = top + i * REPO_ROW - this.repoScroll;
         if (y + REPO_ROW < top || y > bottom) {
            continue;
         }
         float left = this.reposLeft + 6;
         float right = this.reposRight - 6;
         boolean isSelected = repository == selected;
         Ui.row(left, y, right, y + REPO_ROW - 2, hovered == i, isSelected, isSelected);
         boolean encrypted = repository.getEncryption().isEnabled();
         boolean locked = encrypted && !repository.getEncryption().isDecrypted();
         if (locked) {
            Ui.icon(Ui.Icon.LOCK, right - 16, y + 6, 10, Ui.WARNING);
         }
         String count = locked ? "" : String.valueOf(repository.getAccountCount());
         float countWidth = Ui.width(count);
         if (!locked) {
            Ui.textRight(count, right - 8, y + 7, Ui.DIM);
         }
         float nameRight = right - 8 - (locked ? 14 : countWidth) - 6;
         Ui.text(Ui.fit(repository.getName(), nameRight - left - 12), left + 11, y + 7, isSelected ? Ui.TEXT : Ui.MUTED);
      }
      Ui.endScissor();
      int content = repositories.size() * REPO_ROW;
      Ui.scrollbar(this.reposRight - 5, top + 2, bottom - 2, content, this.repoScroll, content - (bottom - top), false);
   }

   private int repoListTop() {
      return this.panelTop + Ui.PANEL_HEADER + 2;
   }

   private int repoListBottom() {
      return this.panelBottom - 36;
   }

   private int repoIndexAt(int mouseX, int mouseY) {
      if (!this.showRepos || mouseX < this.reposLeft + 6 || mouseX > this.reposRight - 6 || mouseY < this.repoListTop() || mouseY >= this.repoListBottom()) {
         return -1;
      }
      int index = (mouseY - this.repoListTop() + this.repoScroll) / REPO_ROW;
      return index >= 0 && index < this.storageManager.getRepositories().size() ? index : -1;
   }

   private void drawAccounts(int mouseX, int mouseY, float partialTicks) {
      Ui.panel(this.accountsLeft, this.panelTop, this.accountsRight, this.panelBottom);
      AccountRepository repository = this.getSelectedRepository();
      String title = repository == null ? "Accounts" : repository.getName();
      String count = null;
      if (repository != null && repository.getEncryption().isDecrypted()) {
         int total = repository.getAccountCount();
         int shown = repository.getViewingAccountList().size();
         count = shown == total ? String.valueOf(total) : shown + " of " + total;
      }
      float titleRight = this.sortButton.visible ? this.sortButton.xPosition - 8 : this.accountsRight - 10;
      Ui.icon(Ui.Icon.USER, this.accountsLeft + 10, this.panelTop + 7, 10, Ui.ACCENT);
      String fittedTitle = Ui.fit(Ui.bold(), title, titleRight - this.accountsLeft - 60);
      Ui.textBold(fittedTitle, this.accountsLeft + 26, this.panelTop + 8, Ui.TEXT);
      if (count != null) {
         Ui.text(count, this.accountsLeft + 26 + Ui.bold().width(fittedTitle) + 6, this.panelTop + 8, Ui.DIM);
      }

      if (repository != null && !repository.getEncryption().isDecrypted()) {
         int center = (this.accountsLeft + this.accountsRight) / 2;
         int formTop = this.passwordField.yPosition;
         Ui.icon(Ui.Icon.LOCK, center - 8, formTop - 50, 16, Ui.WARNING);
         Ui.textBold("This repository is locked", center - Ui.bold().width("This repository is locked") / 2.0F, formTop - 30, Ui.TEXT);
         Ui.textCentered("Enter its password to see the accounts.", center, formTop - 18, Ui.DIM);
         Ui.field(this.passwordField, "Password", true);
         return;
      }
      if (repository == null) {
         int center = (this.accountsLeft + this.accountsRight) / 2;
         int middle = (this.panelTop + this.panelBottom) / 2;
         Ui.brand(center - 18, middle - 58, 36);
         String heading = this.storageManager.getRepositoryCount() == 0 ? "No repositories yet" : "No repository selected";
         Ui.textBold(heading, center - Ui.bold().width(heading) / 2.0F, middle - 16, Ui.TEXT);
         Ui.textCentered(this.storageManager.getRepositoryCount() == 0 ? "A repository is a named group of accounts." : "Pick one from the list.", center, middle - 4, Ui.DIM);
         return;
      }
      this.accountList.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawDetails() {
      Ui.panel(this.detailsLeft, this.panelTop, this.detailsRight, this.panelBottom);
      Ui.panelHeader(this.detailsLeft, this.panelTop, this.detailsRight, Ui.Icon.CARD, "Details", null);
      float left = this.detailsLeft + 10;
      float right = this.detailsRight - 10;
      float top = this.panelTop + Ui.PANEL_HEADER + 4;
      if (this.hasMultiSelection()) {
         int count = this.multiSelectionAccounts.size();
         Ui.textBold(count + " account" + (count == 1 ? "" : "s") + " selected", left, top + 4, Ui.TEXT);
         Ui.text("Shift-click selects a range.", left, top + 18, Ui.DIM);
         Ui.text("Ctrl-click adds or removes one.", left, top + 29, Ui.DIM);
         Ui.text("Esc clears the selection.", left, top + 40, Ui.DIM);
         return;
      }
      AbstractAccount account = this.detailsAccount();
      if (account == null) {
         float middle = (this.panelTop + this.panelBottom) / 2.0F;
         Ui.icon(Ui.Icon.USER, (left + right) / 2 - 8, middle - 26, 16, Ui.DIM);
         Ui.textCentered("Select an account", (left + right) / 2, middle - 4, Ui.DIM);
         return;
      }
      // Draggable 3D model of the account's skin and cape.
      float stageBottom = top + Math.max(110, Math.min(190, (this.panelBottom - this.panelTop) * 0.42F));
      PlayerHeadCache.Textures textures = this.altManager.getPlayerHeadCache().getTextures(account.getUuid(), account.getUsername());
      ResourceLocation cape = SkinViewer.capeFor(textures, this.altManager.getCapeService().getOptifineCape(account.getUsername()));
      this.detailsViewer.draw((int)left, (int)top, (int)right, (int)stageBottom, textures.getSkin(), textures.isSlim(), cape, this.lastMouseX, this.lastMouseY);
      if (this.altManager.getSessionController().isActive(account)) {
         float chipWidth = Ui.width("ACTIVE") + 8;
         Ui.chip("ACTIVE", left + 6 + chipWidth, top + 8, Ui.ACCENT, true);
      }

      float y = stageBottom + 8;
      Ui.textBold(Ui.fit(Ui.bold(), account.getUsername(), right - left), left, y, Ui.TEXT);
      y += 11;
      Ui.text(Ui.fit(account.getUuid().toString(), right - left), left, y, Ui.DIM);
      y += 15;
      Ui.separator(left, right, y - 4);
      float limit = this.loginButton.yPosition - 6;
      List<AccountFacts.Fact> facts = AccountFacts.of(account);
      List<AccountFacts.Fact> fitting = new ArrayList<>();
      for (AccountFacts.Fact fact : facts) {
         if (y + 13 * (fitting.size() + 1) > limit) {
            break;
         }
         fitting.add(fact);
      }
      AccountFacts.draw(fitting, left, right, y);
   }

   private void drawDock() {
      float left = this.dockLeft;
      float right = this.dockRight;
      float top = this.dockTop;
      float bottom = top + DOCK_HEIGHT;
      Ui.rounded(left - 1, top - 1, right + 1, bottom + 1, 9, 0x50000000);
      Ui.rounded(left, top, right, bottom, 8, Ui.PANEL);
      Ui.outline(left, top, right, bottom, 4, 0x14FFFFFF);
      Ui.brand(left + 8, top + (DOCK_HEIGHT - 18) / 2.0F, 18);
      if (this.searchField.getVisible()) {
         GuiTextField field = this.searchField;
         Ui.rounded(field.xPosition, field.yPosition, field.xPosition + field.width, field.yPosition + field.height, 4, Ui.INSET);
         Ui.outline(field.xPosition, field.yPosition, field.xPosition + field.width, field.yPosition + field.height, 4, field.isFocused() ? Ui.ACCENT_DIM : Ui.BORDER);
         Ui.icon(Ui.Icon.SEARCH, field.xPosition + 5, field.yPosition + 3.5F, 9, Ui.DIM);
         int x = field.xPosition;
         int width = field.width;
         field.xPosition = x + 12;
         field.width = width - 12;
         Ui.fieldContent(field, false);
         field.xPosition = x;
         field.width = width;
         if (field.getText().isEmpty() && !field.isFocused()) {
            Ui.text(Ui.fit("Search accounts...", width - 30), x + 18, field.yPosition + 4, Ui.DIM);
            Ui.textRight("/", x + width - 7, field.yPosition + 4, Ui.DIM);
         }
      }
      float dividerX = this.searchField.getVisible() ? this.searchField.xPosition + this.searchField.width + 4 : left + 34 - 4;
      Ui.divider(dividerX, top + 7, bottom - 7);
      Ui.divider(this.cancelButton.xPosition - 5, top + 7, bottom - 7);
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
      int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
      int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
      if (this.showRepos && mouseX >= this.reposLeft && mouseX < this.reposRight && mouseY >= this.panelTop && mouseY < this.panelBottom) {
         int wheel = Mouse.getEventDWheel();
         if (wheel != 0) {
            this.repoScroll += wheel > 0 ? -REPO_ROW : REPO_ROW;
         }
         super.handleMouseInput();
         return;
      }
      super.handleMouseInput();
      this.accountList.handleMouseInput();
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
      if (SecretText.mouseClicked(mouseX, mouseY, button)) {
         return;
      }
      if (this.showDetails && !this.hasMultiSelection() && this.detailsAccount() != null && this.detailsViewer.mouseClicked(mouseX, mouseY, button)) {
         return;
      }
      int repoIndex = this.repoIndexAt(mouseX, mouseY);
      if (button == 0 && repoIndex >= 0) {
         AccountRepository repository = this.storageManager.getRepositories().get(repoIndex);
         if (repository != this.getSelectedRepository()) {
            this.storageManager.setSelectedRepository(repository);
            this.altManager.getStorageManager().setAutoSaveRequired();
            this.clearMultiSelection();
            this.mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
         }
         return;
      }
      AccountRepository repository = this.getSelectedRepository();
      if (repository != null && repository.getEncryption().isDecrypted()) {
         this.accountList.mouseClicked(mouseX, mouseY, button);
      }
      this.passwordField.mouseClicked(mouseX, mouseY, button);
      this.searchField.mouseClicked(mouseX, mouseY, button);
      super.mouseClicked(mouseX, mouseY, button);
   }

   protected void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.detailsViewer.mouseReleased();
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
      if (unlocked && !this.searchField.isFocused() && typedChar == '/') {
         this.searchField.setFocused(true);
         return;
      }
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
