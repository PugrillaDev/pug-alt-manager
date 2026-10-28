package dev.pugrilla.altmanager.client;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.account.AccountType;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.gui.HeadButton;
import dev.pugrilla.altmanager.network.HypixelBanHandler;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.IChatComponent.Serializer;
import net.minecraft.util.Session;
import net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent;
import net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent;
import net.minecraftforge.client.event.GuiScreenEvent.InitGuiEvent.Post;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

public final class ClientEventListener {
   private static final int ACCOUNT_MANAGER_BUTTON_ID = -258581536;
   private final AltManager altManager;
   private final HypixelBanHandler hypixelBanHandler;
   private boolean initialAccountApplied;

   public ClientEventListener(AltManager altmanager) {
      this.altManager = altmanager;
      this.hypixelBanHandler = new HypixelBanHandler(altmanager);
   }

   @SubscribeEvent
   public void onGuiScreenInit(Post post) {
      if (post.gui instanceof GuiMainMenu) {
         this.setMainMenuButtons((GuiMainMenu)post.gui, post.buttonList);
         if (!this.initialAccountApplied) {
            this.initialAccountApplied = true;
            AbstractAccount lastUsed = this.altManager.getStorageManager().getLastUsedAccount();
            if (lastUsed != null) {
               if (lastUsed.getRepository().getEncryption().isDecrypted()) {
                  this.altManager.getSessionController().useAccount(lastUsed, false, false);
               } else {
                  this.altManager.getMainScreen().setStatus("Unlock your last-used repository to sign in.");
               }
            }
         }
      } else if (post.gui instanceof GuiDisconnected) {
         IChatComponent ichatcomponent = MinecraftReflection.getDisconnectReason((GuiDisconnected)post.gui);
         if (this.isHypixelServer()) {
            UUID current = Minecraft.getMinecraft().getSession().getProfile().getId();
            if (current != null) {
               this.hypixelBanHandler.handleDisconnectMessage(current, ichatcomponent);
            }
         }
         this.refreshRejectedSession(ichatcomponent);
         if (this.altManager.getStorageManager().isMultiplayerButtonVisible() && !post.buttonList.isEmpty()) {
            post.buttonList
               .add(new GuiButton(ACCOUNT_MANAGER_BUTTON_ID, post.gui.width / 2 - 100, ((GuiButton)post.buttonList.get(0)).yPosition + 24, "Alt Manager"));
         }
      } else if (post.gui instanceof GuiMultiplayer && this.altManager.getStorageManager().isMultiplayerButtonVisible()) {
         GuiButton guibutton = new GuiButton(ACCOUNT_MANAGER_BUTTON_ID, post.gui.width - 108, post.gui.height - 28, 100, 20, "Alt Manager");
         if (!this.isConflictingButtons(post.buttonList, guibutton)) {
            post.buttonList.add(guibutton);
         }
      }
   }

   private boolean isConflictingButtons(List<GuiButton> list, GuiButton guibutton) {
      for (GuiButton guibutton1 : list) {
         if (guibutton.xPosition <= guibutton1.xPosition + guibutton1.width && guibutton.yPosition >= guibutton1.yPosition - 10) {
            return true;
         }
      }

      return false;
   }

   private void setMainMenuButtons(GuiMainMenu guimainmenu, List<GuiButton> list) {
      for (GuiButton guibutton : list) {
         if (guibutton.id == 2) {
            list.add(new HeadButton(ACCOUNT_MANAGER_BUTTON_ID, guibutton.xPosition + guibutton.width + 4, guibutton.yPosition, this.altManager));
            return;
         }
      }

      list.add(new GuiButton(ACCOUNT_MANAGER_BUTTON_ID, guimainmenu.width - 104, 4, 100, 20, "Alt Manager"));
   }

   /** Reaching the play state on Hypixel proves the account is not banned there. */
   @SubscribeEvent
   public void onClientConnected(FMLNetworkEvent.ClientConnectedToServerEvent event) {
      if (event.isLocal) {
         return;
      }
      Minecraft.getMinecraft().addScheduledTask(() -> {
         if (this.isHypixelServer()) {
            UUID current = Minecraft.getMinecraft().getSession().getProfile().getId();
            if (current != null) {
               this.altManager.getStorageManager().setBanExpiry(current, HypixelBanHandler.NOT_BANNED);
            }
         }
      });
   }

   @SubscribeEvent
   public void onGuiScreenDraw(DrawScreenEvent drawscreenevent) {
      if ((drawscreenevent.gui instanceof GuiMainMenu || drawscreenevent.gui instanceof GuiMultiplayer || drawscreenevent.gui instanceof GuiSelectWorld)
         && this.altManager.getStorageManager().isShowLoggedInUser()) {
         Minecraft minecraft = drawscreenevent.gui.mc;
         String s = "logged in as " + EnumChatFormatting.GRAY + minecraft.getSession().getUsername();
         int textX = drawscreenevent.gui.width - minecraft.fontRendererObj.getStringWidth(s) - 4;
         HeadButton.drawCurrentSessionHead(this.altManager, textX - 12, 3, 10);
         minecraft.fontRendererObj.drawStringWithShadow(s, textX, 4.0F, -1);
      }
   }

   @SubscribeEvent
   public void onGuiScreenActionPerformed(ActionPerformedEvent actionperformedevent) {
      if (actionperformedevent.button.id == ACCOUNT_MANAGER_BUTTON_ID) {
         this.altManager.getMainScreen().prepareOpen();
         actionperformedevent.gui.mc.displayGuiScreen(this.altManager.getMainScreen());
      }
   }

   public AltManager getAltManager() {
      return this.altManager;
   }

   private boolean isHypixelServer() {
      ServerData server = Minecraft.getMinecraft().getCurrentServerData();
      if (server == null || server.serverIP == null) {
         return false;
      }
      String host = server.serverIP.toLowerCase(Locale.ROOT).split(":")[0].replaceAll("\\.$", "");
      return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
   }

   private void refreshRejectedSession(IChatComponent reason) {
      if (reason == null || !this.altManager.getStorageManager().isAutoRefreshSession()
         || this.altManager.getSessionController().isSwitching()) {
         return;
      }
      String text = (reason.getUnformattedText() + Serializer.componentToJson(reason)).toLowerCase(Locale.ROOT);
      if (!text.contains("invalidsession") && !text.contains("invalid session") && !text.contains("failed to authenticate")) {
         return;
      }
      Session current = Minecraft.getMinecraft().getSession();
      for (AccountRepository repository : this.altManager.getStorageManager().getRepositories()) {
         if (!repository.getEncryption().isDecrypted()) {
            continue;
         }
         for (AbstractAccount account : repository.getAccountList()) {
            if (account.getAccountType() != AccountType.SESSION
               && account.getUuid().equals(current.getProfile().getId()) && account.getAccessToken().equals(current.getToken())) {
               this.altManager.getStorageManager().setSelectedRepository(repository);
               repository.setSelectedAccount(account);
               this.altManager.getSessionController().useAccount(account, false, true);
               return;
            }
         }
      }
   }

   public HypixelBanHandler getServerBanHandler() {
      return this.hypixelBanHandler;
   }
}
