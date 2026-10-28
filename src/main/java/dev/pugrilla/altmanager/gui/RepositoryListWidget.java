package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;

public final class RepositoryListWidget extends GuiListExtended {
   private final List<AccountRepository> repositories;
   private final AltManager altManager;
   private static final EmptyAccountListEntry NO_REPOSITORIES = new EmptyAccountListEntry("No repositories yet. Create one or import a file.");

   public RepositoryListWidget(Minecraft minecraft, AltManager altmanager) {
      super(minecraft, 0, 0, 32, 0, 30);
      this.repositories = altmanager.getStorageManager().getRepositories();
      this.altManager = altmanager;
   }

   @Override
   public int getListWidth() {
      return AccountListWidget.listWidthFor(this.width);
   }

   @Override
   protected int getScrollBarX() {
      return this.width / 2 + this.getListWidth() / 2 + 4;
   }

   protected boolean isSelected(int i) {
      return false;
   }

   public IGuiListEntry getListEntry(int i) {
      return this.repositories.isEmpty() ? NO_REPOSITORIES : this.repositories.get(i);
   }

   protected int getSize() {
      return Math.max(1, this.repositories.size());
   }
}
