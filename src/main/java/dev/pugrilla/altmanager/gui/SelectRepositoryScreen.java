package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.RepositoryFileCodec;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import java.util.function.Consumer;
import dev.pugrilla.jnafilechooser.api.WindowsFileChooser;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class SelectRepositoryScreen extends GuiScreen {
   private final GuiScreen previousScreen;
   private final AltManager altManager;
   private final String title;
   private final Consumer<AccountRepository> selectionConsumer;
   private final AccountRepository originalRepository;
   private RepositoryListWidget repositoryList;
   private GuiButton manageButton;
   private GuiButton deleteAllButton;
   private GuiButton importButton;
   private GuiButton createButton;
   private GuiButton confirmButton;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private static final int PAGE_WIDTH = 560;
   private GuiButton barBackButton;
   private int cardBottom;

   public SelectRepositoryScreen(GuiScreen guiscreen, AltManager altmanager, Consumer<AccountRepository> consumer) {
      this(guiscreen, altmanager, consumer == null ? "Repositories" : "Select a repository", consumer);
   }

   public SelectRepositoryScreen(GuiScreen guiscreen, AltManager altmanager, String title, Consumer<AccountRepository> consumer) {
      this.previousScreen = guiscreen;
      this.altManager = altmanager;
      this.title = title;
      this.selectionConsumer = consumer;
      this.originalRepository = altmanager.getStorageManager().getSelectedRepository();
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      if (this.repositoryList == null) {
         this.repositoryList = new RepositoryListWidget(this.mc, this.altManager);
      }

      int left = UiPage.left(this, PAGE_WIDTH);
      int right = left + UiPage.width(this, PAGE_WIDTH);
      int top = UiPage.CONTENT_TOP;
      int rows = Math.max(1, this.altManager.getStorageManager().getRepositoryCount());
      this.cardBottom = Math.min(this.height - 44, top + 40 + rows * 32 + 8);
      this.repositoryList.setArea(left + 4, top + 34, right - 4, this.cardBottom - 6, this.height);
      this.buttonList.clear();
      this.buttonList.add(this.barBackButton = UiPage.backButton(9, this));
      this.buttonList.add(this.deleteAllButton = new UiButton(3, right - 14 - 84, top + 8, 84, 18, "Delete all").ghost().icon(Ui.Icon.TRASH));
      this.buttonList.add(this.importButton = new UiButton(7, right - 14 - 84 - 4 - 70, top + 8, 70, 18, "Import").ghost().icon(Ui.Icon.ARROW_RIGHT));
      this.buttonList.add(this.createButton = new UiButton(4, right - 14 - 84 - 4 - 70 - 4 - 60, top + 8, 60, 18, "New").ghost().icon(Ui.Icon.PLUS));
      this.buttonList.add(this.manageButton = new UiButton(1, left, this.cardBottom + 12, 90, 20, "Manage").icon(Ui.Icon.SLIDERS));
      this.buttonList.add(this.confirmButton = new UiButton(6, right - 100, this.cardBottom + 12, 100, 20, this.selectionConsumer == null ? "Done" : "Move here").primary());
      this.setButtonsEnabled();
   }

   private void setButtonsEnabled() {
      AccountRepository target = this.altManager.getStorageManager().getSelectedRepository();
      this.manageButton.enabled = target != null;
      this.deleteAllButton.visible = this.altManager.getStorageManager().getRepositoryCount() != 0;
      if (this.selectionConsumer != null) {
         this.confirmButton.enabled = target != null && target.getEncryption().isDecrypted() && target != this.originalRepository;
         this.manageButton.visible = this.deleteAllButton.visible = this.createButton.visible = false;
      }
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == Keyboard.KEY_ESCAPE) {
         if (this.selectionConsumer != null) {
            this.altManager.getStorageManager().setSelectedRepository(this.originalRepository);
         }
         this.mc.displayGuiScreen(this.previousScreen);
      } else if (i == Keyboard.KEY_RETURN && this.confirmButton.enabled) {
         this.back();
      }
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.barBackButton) {
         this.keyTyped('\0', Keyboard.KEY_ESCAPE);
      } else if (guibutton == this.createButton) {
         this.mc.displayGuiScreen(new CreateRepositoryScreen(this, this.altManager));
      } else if (guibutton == this.confirmButton) {
         this.back();
      } else if (guibutton == this.manageButton) {
         AccountRepository repository = this.altManager.getStorageManager().getSelectedRepository();
         if (repository != null) {
            this.mc.displayGuiScreen(new ManageRepositoryScreen(this, this.altManager, repository));
         }
      } else if (guibutton == this.deleteAllButton) {
         int count = this.altManager.getStorageManager().getRepositoryCount();
         this.mc.displayGuiScreen(new ConfirmScreen((confirmed, id) -> {
            this.mc.displayGuiScreen(this);
            if (confirmed) {
               this.altManager.getStorageManager().deleteAllRepositories();
            }
         }, "Delete " + EnumChatFormatting.GRAY + count + EnumChatFormatting.RESET + " repositor" + (count == 1 ? "y" : "ies") + " and every account in them?",
            "This cannot be undone. Export anything you want to keep first.", 0));
      } else if (guibutton == this.importButton) {
         this.importRepositories();
      }
   }

   private void importRepositories() {
      this.altManager.getThreadPool().execute(() -> {
         WindowsFileChooser chooser = new WindowsFileChooser(Objects.requireNonNull(System.getProperty("user.home"), new File("").getAbsolutePath()));
         chooser.setMultiSelectionEnabled(true);
         chooser.setTitle("Import Repository");
         chooser.setMaxNumberOfFiles(32);
         chooser.showOpenDialog(null);

         int imported = 0;
         int failed = 0;
         for (File file : chooser.getSelectedFiles()) {
            try {
               RepositoryFileCodec.importRepository(this.altManager, Files.readAllBytes(file.toPath()));
               imported++;
            } catch (Throwable throwable) {
               failed++;
               this.altManager.getLogger().warn("Failed to import repository file {}", new Object[]{file.getAbsolutePath(), throwable});
            }
         }
         if (imported + failed > 0) {
            String message = imported > 0
               ? EnumChatFormatting.GREEN + "Imported " + imported + " repositor" + (imported == 1 ? "y" : "ies") + (failed > 0 ? ", " + failed + " failed" : "") + "."
               : "Could not import the selected file" + (failed == 1 ? "" : "s") + ". Check the log for details.";
            this.mc.addScheduledTask(() -> this.statusRenderer.setStatus(message, 4000));
         }
      });
   }

   public void updateScreen() {
      this.setButtonsEnabled();
   }

   public void drawScreen(int i, int j, float f) {
      UiPage.chrome(this, this.selectionConsumer == null ? null : "Repositories", this.title);
      int left = UiPage.left(this, PAGE_WIDTH);
      int right = left + UiPage.width(this, PAGE_WIDTH);
      int top = UiPage.CONTENT_TOP;
      int count = this.altManager.getStorageManager().getRepositoryCount();
      Ui.panel(left, top, right, this.cardBottom);
      Ui.icon(Ui.Icon.FOLDER, left + 12, top + 12, 10, Ui.ACCENT);
      Ui.textBold(count + " repositor" + (count == 1 ? "y" : "ies"), left + 28, top + 13, Ui.TEXT);
      Ui.separator(left + 8, right - 8, top + 31);
      this.repositoryList.drawScreen(i, j, f);
      super.drawScreen(i, j, f);
      this.statusRenderer.drawFooter(this.width / 2, this.cardBottom - 22, right - left - 20);
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      this.repositoryList.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   protected void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.repositoryList.mouseReleased(mouseX, mouseY, state);
   }

   public void handleMouseInput() throws IOException {
      this.repositoryList.handleMouseInput();
      super.handleMouseInput();
   }

   private void back() {
      if (this.selectionConsumer != null) {
         AccountRepository target = this.altManager.getStorageManager().getSelectedRepository();
         this.altManager.getStorageManager().setSelectedRepository(this.originalRepository);
         this.selectionConsumer.accept(target);
      }

      this.mc.displayGuiScreen(this.previousScreen);
   }

   public AltManager getAltManager() {
      return this.altManager;
   }
}
