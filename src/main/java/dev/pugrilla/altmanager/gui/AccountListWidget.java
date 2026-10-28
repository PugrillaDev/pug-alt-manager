package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.storage.StorageManager;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;

public final class AccountListWidget extends GuiListExtended {
   public static final int ROW_HEIGHT = 36;
   private final StorageManager storageManager;
   private static final EmptyAccountListEntry EMPTY_REPOSITORY = new EmptyAccountListEntry("This repository has no accounts yet. Press Add to get started.");
   private static final EmptyAccountListEntry NO_SEARCH_RESULTS = new EmptyAccountListEntry("No accounts match your search.");
   private static final EmptyAccountListEntry NO_REPOSITORY_SELECTED = new EmptyAccountListEntry("Create or select an account repository to get started.");

   public AccountListWidget(Minecraft minecraft, int i, int j, StorageManager StorageManager) {
      super(minecraft, i, j, 32, j - 64, ROW_HEIGHT);
      this.storageManager = StorageManager;
   }

   /** Rows stretch with the window instead of staying fixed at the vanilla 220 pixels. */
   public static int listWidthFor(int screenWidth) {
      return Math.max(220, Math.min(screenWidth - 60, 420));
   }

   @Override
   public int getListWidth() {
      return listWidthFor(this.width);
   }

   @Override
   protected int getScrollBarX() {
      return this.width / 2 + this.getListWidth() / 2 + 4;
   }

   protected boolean isSelected(int i) {
      return false;
   }

   public IGuiListEntry getListEntry(int i) {
      AccountRepository AccountRepository = this.storageManager.getSelectedRepository();
      return AccountRepository == null
         ? NO_REPOSITORY_SELECTED
         : (AccountRepository.getViewingAccountList().isEmpty() ? (AccountRepository.getAccountCount() == 0 ? EMPTY_REPOSITORY : NO_SEARCH_RESULTS) : AccountRepository.getViewingAccountList().get(i));
   }

   protected int getSize() {
      AccountRepository AccountRepository = this.storageManager.getSelectedRepository();
      if (AccountRepository == null) {
         return 1;
      } else {
         return !AccountRepository.getEncryption().isDecrypted() ? 0 : (AccountRepository.getViewingAccountList().isEmpty() ? 1 : AccountRepository.getViewingAccountList().size());
      }
   }

   /** Scrolls the smallest distance that brings the given row fully into view. */
   public void ensureVisible(int index) {
      int rowTop = index * this.slotHeight;
      int rowBottom = rowTop + this.slotHeight;
      int viewHeight = this.bottom - this.top - 4;
      int scrolled = this.getAmountScrolled();
      if (rowTop < scrolled) {
         this.scrollBy(rowTop - scrolled);
      } else if (rowBottom > scrolled + viewHeight) {
         this.scrollBy(rowBottom - viewHeight - scrolled);
      }
   }

   public void scrollToTop() {
      this.scrollBy(-this.getAmountScrolled());
   }
}
