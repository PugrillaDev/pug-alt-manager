package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class PreferencesScreen extends GuiScreen {
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private GuiButton doubleClickActionButton;
   private GuiButton multiplayerVisibilityButton;
   private GuiButton loggedInUserButton;
   private GuiButton autoRefreshButton;
   private GuiButton integrationsButton;
   private GuiButton confirmButton;

   public PreferencesScreen(AltManager altmanager, GuiScreen guiscreen) {
      this.altManager = altmanager;
      this.previousScreen = guiscreen;
   }

   public void initGui() {
      this.buttonList.clear();
      this.buttonList.add(this.confirmButton = new GuiButton(0, this.width / 2 - 100, this.height - 28, 200, 20, "Done"));
      this.buttonList.add(this.doubleClickActionButton = new GuiButton(1, this.width / 2 - 110, 40, 220, 20, ""));
      this.buttonList.add(this.multiplayerVisibilityButton = new GuiButton(2, this.width / 2 - 110, 64, 220, 20, ""));
      this.buttonList.add(this.loggedInUserButton = new GuiButton(3, this.width / 2 - 110, 88, 220, 20, ""));
      this.buttonList.add(this.autoRefreshButton = new GuiButton(4, this.width / 2 - 110, 112, 220, 20, ""));
      this.buttonList.add(this.integrationsButton = new GuiButton(5, this.width / 2 - 110, 144, 220, 20, "Integrations..."));
      this.setButtonText();
      super.initGui();
   }

   private void setButtonText() {
      this.doubleClickActionButton.displayString = "Double-click action: "
         + EnumChatFormatting.GRAY
         + this.altManager.getStorageManager().getAccountDoubleClickAction().getName();
      this.multiplayerVisibilityButton.displayString = "Multiplayer shortcuts: " + this.formatBooleanState(this.altManager.getStorageManager().isMultiplayerButtonVisible());
      this.loggedInUserButton.displayString = "Show logged-in account: " + this.formatBooleanState(this.altManager.getStorageManager().isShowLoggedInUser());
      this.autoRefreshButton.displayString = "Auto-refresh sessions: " + this.formatBooleanState(this.altManager.getStorageManager().isAutoRefreshSession());
   }

   private String formatBooleanState(boolean flag) {
      return flag ? EnumChatFormatting.GREEN + "On" : EnumChatFormatting.RED + "Off";
   }

   public void drawScreen(int i, int j, float f) {
      this.drawDefaultBackground();
      this.drawCenteredString(this.fontRendererObj, "Preferences", this.width / 2, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, "Changes are saved automatically.", this.width / 2, 20, ColorUtils.TEXT_SECONDARY);
      this.altManager.getMainScreen().drawSmallStringWithShadow(
         EnumChatFormatting.GRAY + AltManager.MOD_NAME + " " + AltManager.VERSION + "  |  Maintained by PugrillaDev. Not for sale.", 3.0F, this.height - 7, -1);
      super.drawScreen(i, j, f);
      if (this.doubleClickActionButton.isMouseOver()) {
         this.drawCreativeTabHoveringText(
            "Double-clicking an account in the list will " + EnumChatFormatting.GRAY + this.altManager.getStorageManager().getAccountDoubleClickAction().getDescription() + ".", i, j);
      } else if (this.loggedInUserButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Shows the current account's head and name in the top right of the main menu, world list and server list.", i, j);
      } else if (this.multiplayerVisibilityButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Adds a Multiplayer button to the account manager and an Alt Manager button to the server list and disconnect screens.", i, j);
      } else if (this.autoRefreshButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Renews expired or rejected sessions automatically before using an account, and after an invalid-session disconnect.", i, j);
      } else if (this.integrationsButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("URLs and keys for the client status API and the Lunar locker API used by the Clients screen.", i, j);
      }
   }

   public void updateScreen() {
      this.setButtonText();
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == Keyboard.KEY_ESCAPE || i == Keyboard.KEY_RETURN) {
         this.mc.displayGuiScreen(this.previousScreen);
      }
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.confirmButton) {
         this.mc.displayGuiScreen(this.previousScreen);
      } else if (guibutton == this.integrationsButton) {
         this.mc.displayGuiScreen(new IntegrationsScreen(this.altManager, this));
      } else {
         if (guibutton == this.doubleClickActionButton) {
            this.altManager.getStorageManager().setAccountDoubleClickAction(this.altManager.getStorageManager().getAccountDoubleClickAction().next());
         }

         if (guibutton == this.multiplayerVisibilityButton) {
            this.altManager.getStorageManager().setMultiplayerButtonVisible(!this.altManager.getStorageManager().isMultiplayerButtonVisible());
         }

         if (guibutton == this.loggedInUserButton) {
            this.altManager.getStorageManager().setShowLoggedInUser(!this.altManager.getStorageManager().isShowLoggedInUser());
         }

         if (guibutton == this.autoRefreshButton) {
            this.altManager.getStorageManager().setAutoRefreshSession(!this.altManager.getStorageManager().isAutoRefreshSession());
         }

         this.altManager.getStorageManager().setAutoSaveRequired();
         this.setButtonText();
      }
   }
}
