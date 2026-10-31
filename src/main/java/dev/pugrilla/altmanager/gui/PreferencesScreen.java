package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.FileStorageManager;

import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/** Settings page: toggles and choices as rows with descriptions, saved as soon as they change. */
public final class PreferencesScreen extends GuiScreen {
   private static final int WIDTH = 520;
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private UiRow doubleClickActionButton;
   private UiRow multiplayerVisibilityButton;
   private UiRow loggedInUserButton;
   private UiRow autoRefreshButton;
   private GuiButton confirmButton;
   private int generalTop;

   public PreferencesScreen(AltManager altmanager, GuiScreen guiscreen) {
      this.altManager = altmanager;
      this.previousScreen = guiscreen;
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      FileStorageManager storage = this.altManager.getStorageManager();
      this.buttonList.clear();
      this.buttonList.add(this.confirmButton = UiPage.backButton(0, this));
      this.buttonList.add(this.doubleClickActionButton = new UiRow(1, "Double-click an account", "What happens when you double-click a row")
         .withIcon(Ui.Icon.LOGIN).withValue(() -> storage.getAccountDoubleClickAction().getName()));
      this.buttonList.add(this.autoRefreshButton = new UiRow(4, "Auto-refresh sessions", "Renew expired sessions before use and after an invalid-session kick")
         .withIcon(Ui.Icon.SORT).withToggle(storage::isAutoRefreshSession));
      this.buttonList.add(this.multiplayerVisibilityButton = new UiRow(2, "Multiplayer shortcuts", "Alt Manager buttons on the server list and disconnect screen")
         .withIcon(Ui.Icon.ARROW_RIGHT).withToggle(storage::isMultiplayerButtonVisible));
      this.buttonList.add(this.loggedInUserButton = new UiRow(3, "Show signed-in account", "Head and name in the corner of the title and server menus")
         .withIcon(Ui.Icon.USER).withToggle(storage::isShowLoggedInUser));
      int left = UiPage.left(this, WIDTH);
      int right = left + UiPage.width(this, WIDTH);
      this.generalTop = UiPage.CONTENT_TOP;
      UiPage.stack(Arrays.asList(this.doubleClickActionButton, this.autoRefreshButton, this.multiplayerVisibilityButton, this.loggedInUserButton),
         left, right, this.generalTop + UiPage.CARD_TITLE_WITH_DESCRIPTION);
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiPage.chrome(this, null, "Preferences");
      int left = UiPage.left(this, WIDTH);
      int right = left + UiPage.width(this, WIDTH);
      UiPage.card(left, this.generalTop, right, this.generalTop + UiPage.cardHeight(true, 4), "General", "Changes are saved as soon as you make them.");
      String footer = AltManager.MOD_NAME + " " + AltManager.VERSION + "  ·  Maintained by PugrillaDev. Not for sale.";
      Ui.textCentered(footer, this.width / 2.0F, this.height - 16, Ui.DIM);
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.doubleClickActionButton.isMouseOver()) {
         Ui.tooltip(this, "Double-clicking an account will " + this.altManager.getStorageManager().getAccountDoubleClickAction().getDescription() + ".", mouseX, mouseY);
      }
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == Keyboard.KEY_ESCAPE || i == Keyboard.KEY_RETURN) {
         this.mc.displayGuiScreen(this.previousScreen);
      }
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      FileStorageManager storage = this.altManager.getStorageManager();
      if (guibutton == this.confirmButton) {
         this.mc.displayGuiScreen(this.previousScreen);
         return;
      } else if (guibutton == this.doubleClickActionButton) {
         storage.setAccountDoubleClickAction(storage.getAccountDoubleClickAction().next());
      } else if (guibutton == this.multiplayerVisibilityButton) {
         storage.setMultiplayerButtonVisible(!storage.isMultiplayerButtonVisible());
      } else if (guibutton == this.loggedInUserButton) {
         storage.setShowLoggedInUser(!storage.isShowLoggedInUser());
      } else if (guibutton == this.autoRefreshButton) {
         storage.setAutoRefreshSession(!storage.isAutoRefreshSession());
      }
      this.altManager.getStorageManager().setAutoSaveRequired();
   }
}
