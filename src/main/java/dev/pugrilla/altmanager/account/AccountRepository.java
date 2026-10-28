package dev.pugrilla.altmanager.account;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.gui.AltManagerScreen;
import dev.pugrilla.altmanager.storage.RepositoryEncryption;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumChatFormatting;

public final class AccountRepository implements IGuiListEntry {
   private final AltManager altManager;
   private String name;
   private final long creationTime;
   private long lastAccessed;
   private final List<AbstractAccount> accounts = new ArrayList<>();
   private AbstractAccount selectedAccount;
   private RepositoryEncryption encryption;
   private volatile List<AbstractAccount> viewingAccounts;

   public AccountRepository(String s, AltManager altmanager, long i, RepositoryEncryption RepositoryEncryption) {
      this.altManager = altmanager;
      this.creationTime = i;
      this.encryption = RepositoryEncryption;
      this.setName(s);
   }

   public void setLastAccessed(long i) {
      this.lastAccessed = i;
   }

   public long getLastAccessed() {
      return this.lastAccessed;
   }

   public RepositoryEncryption getEncryption() {
      return this.encryption;
   }

   public boolean isUnlocked() {
      return this.encryption.isDecrypted();
   }

   /**
    * Replaces the password protection of an unlocked repository. Every account re-encrypts itself lazily with the
    * new key on the next save, so the repository must be fully decrypted first.
    */
   public void setEncryption(RepositoryEncryption replacement) {
      if (!this.encryption.isDecrypted()) {
         throw new IllegalStateException("Unlock the repository before changing its password");
      }
      for (AbstractAccount account : this.accounts) {
         if (account.hasPendingEncryptedData()) {
            throw new IllegalStateException("Account " + account.getUsername() + " is still waiting for decryption");
         }
      }
      this.encryption = replacement;
      this.invalidateViewingAccountList();
      this.requestAutoSave();
   }

   /** Re-encrypts every account with the current key and forgets the password until it is entered again. */
   public void lock() throws IOException {
      if (!this.encryption.isEnabled() || !this.encryption.isDecrypted()) {
         return;
      }
      for (AbstractAccount account : this.accounts) {
         account.prepareForLock();
      }
      this.encryption.lock();
      this.invalidateViewingAccountList();
      this.requestAutoSave();
   }

   public long getCreationTime() {
      return this.creationTime;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String s) {
      if (!AltManagerUtils.isValidRepositoryName(s)) {
         throw new IllegalArgumentException("Invalid repository name: " + s);
      }

      this.name = s;
   }

   public List<AbstractAccount> getViewingAccountList() {
      List<AbstractAccount> list = this.viewingAccounts;
      if (list == null) {
         this.createViewingAccountList();
         list = this.viewingAccounts;
      }

      return list;
   }

   private void createViewingAccountList() {
      AccountSortMode AccountSortMode = this.altManager.getStorageManager().getAccountSortMode();
      ArrayList<AbstractAccount> arraylist = new ArrayList<>(this.accounts);
      arraylist.sort(AccountSortMode.getComparator());
      String s = this.altManager.getStorageManager().getSearchTerm().toLowerCase(Locale.ROOT);
      if (!s.isEmpty()) {
         arraylist.removeIf(account -> !account.getUsername().toLowerCase(Locale.ROOT).contains(s));
      }

      this.viewingAccounts = arraylist;
   }

   public List<AbstractAccount> getAccountList() {
      return this.accounts;
   }

   public void addAccount(AbstractAccount AbstractAccount) {
      if (this.accounts.contains(AbstractAccount)) {
         throw new IllegalStateException("account already exists");
      }

      if (AbstractAccount.getRepository() != null) {
         throw new IllegalStateException(String.format("cannot add account %s to %s, already owned by %s", AbstractAccount, this, AbstractAccount.getRepository()));
      }

      if (AbstractAccount.getCreationTime() == 0L) {
         AbstractAccount.setCreationTime(System.currentTimeMillis());
      }

      AbstractAccount.setRepository(this);
      this.accounts.add(AbstractAccount);
      if (this.accounts.size() == 1) {
         this.setSelectedAccount(AbstractAccount);
      }

      this.invalidateViewingAccountList();
   }

   public void invalidateViewingAccountList() {
      this.viewingAccounts = null;
   }

   public void deleteAccount(AbstractAccount AbstractAccount) {
      if (this.accounts.remove(AbstractAccount)) {
         if (this.selectedAccount == AbstractAccount) {
            this.selectedAccount = this.accounts.isEmpty() ? null : this.accounts.get(0);
         }
         AbstractAccount.setRepository(null);
         this.requestAutoSave();
         this.invalidateViewingAccountList();
      }
   }

   public void deleteAllAccounts() {
      while (!this.accounts.isEmpty()) {
         this.deleteAccount((AbstractAccount)this.accounts.get(0));
      }
   }

   public AltManager getAltManager() {
      return this.altManager;
   }

   public int getAccountCount() {
      return this.accounts.size();
   }

   public void setSelected(int i, int j, int k) {
   }

   public void drawEntry(int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered) {
      Minecraft minecraft = Minecraft.getMinecraft();
      AltManagerScreen screen = this.altManager.getMainScreen();
      boolean selected = screen.getSelectedRepository() == this;
      GlStateManager.enableBlend();
      int panel = selected ? ColorUtils.rgba(70, 72, 78, 205) : hovered ? ColorUtils.rgba(52, 54, 60, 190) : ColorUtils.rgba(38, 40, 44, 160);
      Gui.drawRect(x - 1, y - 1, x + width - 3, y + height + 1, panel);
      if (selected) {
         Gui.drawRect(x - 1, y - 1, x + 1, y + height + 1, 0xFF9DF3B5);
      }
      int brightness = selected ? 255 : hovered ? 230 : 200;
      String title = this.name;
      minecraft.fontRendererObj.drawStringWithShadow(title, x + width / 2.0F - minecraft.fontRendererObj.getStringWidth(title) / 2.0F, y + 3, ColorUtils.grayscale(brightness));
      ArrayList<String> details = new ArrayList<>(3);
      details.add(EnumChatFormatting.AQUA.toString() + this.getAccountCount() + EnumChatFormatting.RESET + " account" + (this.getAccountCount() == 1 ? "" : "s"));
      details.add(this.lastAccessed == 0L ? "never opened" : "opened " + AltManagerUtils.formatRelativeTime(this.lastAccessed, " ago"));
      if (this.encryption.isEnabled()) {
         details.add(this.encryption.isDecrypted() ? EnumChatFormatting.GREEN + "unlocked" : EnumChatFormatting.GOLD + "locked");
      }
      String subtitle = String.join(EnumChatFormatting.DARK_GRAY + "  |  " + EnumChatFormatting.RESET, details);
      minecraft.fontRendererObj.drawStringWithShadow(subtitle, x + width / 2.0F - minecraft.fontRendererObj.getStringWidth(subtitle) / 2.0F, y + 14, ColorUtils.grayscale(brightness - 50));
   }

   public boolean mousePressed(int i, int j, int k, int l, int i1, int j1) {
      this.altManager.getStorageManager().setSelectedRepository(this);
      this.altManager.getStorageManager().setAutoSaveRequired();
      return true;
   }

   public void mouseReleased(int i, int j, int k, int l, int i1, int j1) {
   }

   public void setSelectedAccount(AbstractAccount AbstractAccount) {
      if (this.selectedAccount != AbstractAccount) {
         if (!this.accounts.contains(AbstractAccount)) {
            throw new IllegalArgumentException("tried to add account we dont own: " + AbstractAccount + " -> " + this);
         }

         this.selectedAccount = AbstractAccount;
         this.requestAutoSave();
      }
   }

   private void requestAutoSave() {
      // Restoring accounts happens before AltManager publishes its storageManager field.
      if (this.altManager != null) {
         dev.pugrilla.altmanager.storage.FileStorageManager storage = this.altManager.getStorageManager();
         if (storage != null) {
            storage.setAutoSaveRequired();
         }
      }
   }

   public AbstractAccount getSelectedAccount() {
      return this.selectedAccount;
   }

   @Override
   public String toString() {
      return "AccountRepository{name='"
         + this.name
         + '\''
         + ", creationTime="
         + this.creationTime
         + ", accounts="
         + this.accounts.size()
         + ", selectedAccount="
         + (this.selectedAccount == null ? null : this.selectedAccount.getUsername())
         + ", encrypted="
         + this.encryption.isEnabled()
         + '}';
   }
}
