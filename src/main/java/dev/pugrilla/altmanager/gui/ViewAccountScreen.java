package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.client.SessionController;
import dev.pugrilla.altmanager.network.IpLockPolicy;
import dev.pugrilla.altmanager.network.NetworkProfile;
import dev.pugrilla.altmanager.network.ProxyConfig;
import dev.pugrilla.altmanager.network.PublicIpLookup;
import dev.pugrilla.altmanager.skin.CapeService;
import dev.pugrilla.altmanager.skin.PlayerHeadCache;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;

import com.mojang.authlib.exceptions.AuthenticationException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public final class ViewAccountScreen extends GuiScreen {
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private GuiTextField usernameField;
   private GuiButton setUsernameButton;
   private GuiButton refreshButton;
   private GuiButton banCheckButton;
   private GuiButton capeEditorButton;
   private UiRow proxyButton;
   private UiRow ipLockButton;
   private GuiButton copySessionButton;
   private GuiButton copyTokenButton;
   private GuiButton copyCodeButton;
   private GuiButton copyUuidButton;
   private GuiButton skinSettingsButton;
   private GuiButton capesButton;
   private GuiButton deleteButton;
   private GuiButton moveButton;
   private GuiButton backButton;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private String originalUsername;
   private String capeEditorLink;

   public ViewAccountScreen(AltManager altmanager, GuiScreen guiscreen, AbstractAccount AbstractAccount) {
      this.altManager = altmanager;
      this.previousScreen = guiscreen;
      this.account = AbstractAccount;
      this.taskLock = new AsyncTaskLock(altmanager, throwable -> this.statusRenderer.setStatus("Something went wrong. Check the log for details.", 5000));
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      if (this.usernameField == null) {
         this.usernameField = new GuiTextField(0, Ui.font(), 0, 0, 160, 20);
         this.usernameField.setMaxStringLength(16);
         this.usernameField.setText(this.originalUsername = this.account.getUsername());
      }
      this.buttonList.clear();
      this.buttonList.add(this.backButton = UiPage.backButton(1, this));
      this.buttonList.add(this.setUsernameButton = new UiButton(0, 0, 0, 52, 20, "Save").primary());
      this.buttonList.add(this.skinSettingsButton = new UiRow(2, "Skin", "Upload a file, copy a player or roll a random one").withIcon(Ui.Icon.USER).navigates());
      this.buttonList.add(this.capesButton = new UiRow(12, "Capes", "Pick which official cape this account wears").withIcon(Ui.Icon.CARD).navigates());
      this.buttonList.add(this.capeEditorButton = new UiRow(9, "OptiFine cape", "Design one in the OptiFine cape editor").withIcon(Ui.Icon.ARROW_RIGHT).withAction("Open"));
      this.buttonList.add(this.refreshButton = new UiRow(5, "Refresh session", "Get a fresh access token").withIcon(Ui.Icon.SORT).withAction("Refresh"));
      this.buttonList.add(this.banCheckButton = new UiRow(6, "Hypixel ban check", "Connects briefly to see if Hypixel lets it in").withIcon(Ui.Icon.CHECK).withAction("Check"));
      this.buttonList.add(this.proxyButton = new UiRow(13, "Proxy", null).withIcon(Ui.Icon.GLOBE).withValue(() -> {
         ProxyConfig proxy = this.networkProfile().getProxy();
         return proxy == null ? "Direct" : proxy.getType().getLabel();
      }));
      this.buttonList.add(this.ipLockButton = new UiRow(14, "IP lock", null).withIcon(Ui.Icon.LOCK).withAction("Lock"));
      this.buttonList.add(this.copySessionButton = new UiRow(7, "Session", "name:uuid:token, for a Session account").withIcon(Ui.Icon.LOGIN).withAction("Copy"));
      this.buttonList.add(this.copyCodeButton = new UiRow(8, "Share code", "Obfuscated session for the paste button").withIcon(Ui.Icon.LOCK).withAction("Copy"));
      this.buttonList.add(this.copyTokenButton = new UiRow(10, "Access token", "Anyone holding it can play as this account").withIcon(Ui.Icon.UNLOCK).withAction("Copy"));
      this.buttonList.add(this.copyUuidButton = new UiRow(11, "UUID", this.account.getUuid().toString()).withIcon(Ui.Icon.CARD).withAction("Copy"));
      this.buttonList.add(this.moveButton = new UiRow(3, "Move to another repository", null).withIcon(Ui.Icon.MOVE).navigates());
      this.buttonList.add(this.deleteButton = new UiRow(4, "Delete account", "Removes it from this repository for good").withIcon(Ui.Icon.TRASH).withAction("Delete").destructive());
      this.setVisibilityAndEnabled();
      this.layout();
   }

   private static final int PROFILE_WIDTH = 236;
   private static final int CARD_GAP = 10;
   private int profileLeft;
   private int profileRight;
   private boolean twoPane;
   private int scroll;
   private final List<int[]> cards = new ArrayList<>();
   private final List<String> cardTitles = new ArrayList<>();

   /** Places the profile card and the section cards; the section column scrolls when it does not fit. */
   private void layout() {
      int left = UiPage.left(this, 900);
      int width = UiPage.width(this, 900);
      this.twoPane = width >= 600;
      this.profileLeft = left;
      this.profileRight = left + PROFILE_WIDTH;
      int fieldTop = UiPage.CONTENT_TOP + 14 + STAGE_HEIGHT + 24;
      this.usernameField.xPosition = this.profileLeft + 14;
      this.usernameField.yPosition = fieldTop;
      this.usernameField.width = PROFILE_WIDTH - 28 - 58;
      this.setUsernameButton.xPosition = this.profileRight - 14 - 52;
      this.setUsernameButton.yPosition = fieldTop;
      this.setUsernameButton.visible = this.twoPane;
      this.usernameField.setVisible(this.twoPane);

      int sectionsLeft = this.twoPane ? this.profileRight + 12 : left;
      int sectionsRight = left + width;
      boolean twoColumns = sectionsRight - sectionsLeft >= 560;
      int columnWidth = twoColumns ? (sectionsRight - sectionsLeft - CARD_GAP) / 2 : sectionsRight - sectionsLeft;
      List<List<GuiButton>> groups = new ArrayList<>();
      groups.add(Arrays.asList(this.skinSettingsButton, this.capesButton, this.capeEditorButton));
      groups.add(Arrays.asList(this.refreshButton, this.banCheckButton));
      groups.add(Arrays.asList(this.proxyButton, this.ipLockButton));
      groups.add(Arrays.asList(this.copySessionButton, this.copyCodeButton, this.copyTokenButton, this.copyUuidButton));
      groups.add(Arrays.asList(this.moveButton, this.deleteButton));
      String[] titles = {"Appearance", "Session", "Network", "Share", "Manage"};
      this.cards.clear();
      this.cardTitles.clear();
      int[] columnY = {UiPage.CONTENT_TOP - this.scroll, UiPage.CONTENT_TOP - this.scroll};
      int tallest = 0;
      for (int i = 0; i < groups.size(); i++) {
         int column = twoColumns ? (i < 3 ? 0 : 1) : 0;
         int cardLeft = sectionsLeft + column * (columnWidth + CARD_GAP);
         int cardTop = columnY[column];
         int cardHeight = UiPage.cardHeight(false, groups.get(i).size());
         this.cards.add(new int[]{cardLeft, cardTop, cardLeft + columnWidth, cardTop + cardHeight});
         this.cardTitles.add(titles[i]);
         UiPage.stack(groups.get(i), cardLeft, cardLeft + columnWidth, cardTop + UiPage.CARD_TITLE);
         columnY[column] += cardHeight + CARD_GAP;
         tallest = Math.max(tallest, columnY[column] + this.scroll - UiPage.CONTENT_TOP);
      }
      int viewBottom = this.height - 10;
      int maxScroll = Math.max(0, tallest - (viewBottom - UiPage.CONTENT_TOP));
      if (this.scroll > maxScroll) {
         this.scroll = maxScroll;
         this.layout();
         return;
      }
      for (List<GuiButton> group : groups) {
         for (GuiButton row : group) {
            row.visible = row.yPosition >= UiPage.CONTENT_TOP - 2 && row.yPosition + row.height <= viewBottom + 2;
         }
      }
   }

   private static final int STAGE_HEIGHT = 150;
   private final SkinViewer viewer = new SkinViewer();
   private int lastMouseX;
   private int lastMouseY;

   private void setVisibilityAndEnabled() {
      boolean busy = this.taskLock.isLocked() || this.altManager.getSessionController().isSwitching(this.account);
      this.setUsernameButton.enabled = !this.usernameField.getText().equals(this.originalUsername)
         && AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(this.usernameField.getText()).matches()
         && !busy;
      this.skinSettingsButton.enabled = this.backButton.enabled = this.deleteButton.enabled = this.moveButton.enabled = this.refreshButton.enabled = this.banCheckButton.enabled = this.capeEditorButton.enabled = this.capesButton.enabled = !busy;
      this.proxyButton.enabled = this.ipLockButton.enabled = !busy;
      ((UiRow)this.capeEditorButton).setAction(this.capeEditorLink == null ? "Open" : "Copy link");
      NetworkProfile network = this.networkProfile();
      this.proxyButton.setDescription(network.getProxy() == null ? "Joins servers from your own IP" : "Joins through its " + network.getProxy().getType().getLabel() + " proxy");
      this.ipLockButton.setDescription(network.isIpLocked()
         ? "No other account can join from its IP"
         : "Reserve the IP " + (network.getProxy() == null ? "you're on" : "of its proxy") + " for this account");
      this.ipLockButton.setAction(network.isIpLocked() ? "Unlock" : "Lock");
   }

   public void updateScreen() {
      this.setVisibilityAndEnabled();
      this.usernameField.updateCursorCounter();
   }

   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.scroll = Math.max(0, this.scroll + (wheel > 0 ? -24 : 24));
         this.layout();
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      this.layout();
      UiPage.chrome(this, this.account.getRepository() == null ? "Account" : this.account.getRepository().getName(), this.account.getUsername());
      if (this.twoPane) {
         this.drawProfile();
      }
      Ui.scissor(0, UiPage.CONTENT_TOP - 4, this.width, this.height - 6);
      for (int i = 0; i < this.cards.size(); i++) {
         int[] card = this.cards.get(i);
         UiPage.card(card[0], card[1], card[2], card[3], this.cardTitles.get(i), null);
      }
      Ui.endScissor();
      super.drawScreen(mouseX, mouseY, partialTicks);

      SessionController.Status sessionStatus = this.altManager.getSessionController().getStatus(this.account);
      if (sessionStatus != null) {
         StatusMessageRenderer live = new StatusMessageRenderer();
         live.setStatus(sessionStatus.getMessage(), 1000);
         live.drawFooter(this.width / 2, this.height - 24, this.width - 40);
      } else {
         this.statusRenderer.drawFooter(this.width / 2, this.height - 24, this.width - 40);
      }
   }

   private void drawProfile() {
      float left = this.profileLeft;
      float right = this.profileRight;
      float top = UiPage.CONTENT_TOP;
      Ui.panel(left, top, right, this.height - 12);
      float stageLeft = left + 14;
      float stageRight = right - 14;
      float stageTop = top + 14;
      float stageBottom = stageTop + STAGE_HEIGHT;
      PlayerHeadCache.Textures textures = this.altManager.getPlayerHeadCache().getTextures(this.account.getUuid(), this.account.getUsername());
      CapeService.OptifineCape optifine = this.altManager.getCapeService().getOptifineCape(this.account.getUsername());
      this.viewer.draw((int)stageLeft, (int)stageTop, (int)stageRight, (int)stageBottom, textures.getSkin(), textures.isSlim(),
         SkinViewer.capeFor(textures, optifine), this.lastMouseX, this.lastMouseY);
      if (this.altManager.getSessionController().isActive(this.account)) {
         Ui.chip("ACTIVE", stageLeft + 6 + Ui.width("ACTIVE") + 8, stageTop + 8, Ui.ACCENT, true);
      }

      UiPage.label("Username", left + 14, this.usernameField.yPosition - 12);
      Ui.textRight(this.usernameField.getText().length() + "/16", this.usernameField.xPosition + this.usernameField.width, this.usernameField.yPosition - 12, Ui.DIM);
      Ui.field(this.usernameField, "Username");
      float y = this.usernameField.yPosition + 34;
      Ui.separator(left + 14, right - 14, y - 8);
      List<AccountFacts.Fact> fitting = new ArrayList<>();
      for (AccountFacts.Fact fact : AccountFacts.of(this.account)) {
         if (y + 13 * (fitting.size() + 1) > this.height - 20) {
            break;
         }
         fitting.add(fact);
      }
      AccountFacts.draw(fitting, left + 14, right - 14, y);
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.usernameField.textboxKeyTyped(typedChar, keyCode)) {
         this.setVisibilityAndEnabled();
         return;
      }
      if (keyCode == Keyboard.KEY_RETURN && this.setUsernameButton.enabled) {
         this.changeUsername();
      } else if (keyCode == Keyboard.KEY_ESCAPE && this.backButton.enabled) {
         this.back();
      }
      this.setVisibilityAndEnabled();
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.backButton) {
         this.back();
      } else if (guibutton == this.skinSettingsButton) {
         this.mc.displayGuiScreen(new SkinCustomizationScreen(this, this.account, this.altManager));
      } else if (guibutton == this.capesButton) {
         this.mc.displayGuiScreen(new CapesScreen(this.altManager, this, this.account));
      } else if (guibutton == this.setUsernameButton) {
         this.changeUsername();
      } else if (guibutton == this.deleteButton) {
         this.mc.displayGuiScreen(new ConfirmScreen((confirmed, id) -> {
            if (confirmed) {
               this.account.getRepository().deleteAccount(this.account);
               this.back();
            } else {
               this.mc.displayGuiScreen(this);
            }
         }, "Delete account " + EnumChatFormatting.GRAY + this.account.getUsername() + EnumChatFormatting.RESET + "?", "This cannot be undone.", 0));
      } else if (guibutton == this.refreshButton) {
         this.altManager.getSessionController().refreshAccount(this.account);
      } else if (guibutton == this.moveButton) {
         this.mc.displayGuiScreen(new SelectRepositoryScreen(this, this.altManager, "Move " + this.account.getUsername() + " to", repository -> {
            if (repository != null && repository != this.account.getRepository() && repository.getEncryption().isDecrypted()) {
               this.account.getRepository().deleteAccount(this.account);
               repository.addAccount(this.account);
               this.setStatus(EnumChatFormatting.GREEN + "Moved to " + repository.getName() + ".");
            }
         }));
      } else if (guibutton == this.proxyButton) {
         this.mc.displayGuiScreen(new ProxyScreen(this.altManager, this, this.account));
      } else if (guibutton == this.ipLockButton) {
         this.toggleIpLock();
      } else if (guibutton == this.banCheckButton) {
         this.taskLock.execute(this.account::startBanCheck);
      } else if (guibutton == this.capeEditorButton) {
         this.openCapeEditor();
      } else if (guibutton == this.copySessionButton || guibutton == this.copyCodeButton) {
         String s = this.account.getUsername() + ":" + this.account.getUuid().toString().replace("-", "") + ":" + this.account.getAccessToken();
         if (guibutton == this.copyCodeButton) {
            s = AltManagerUtils.encryptString(s);
         }
         GuiScreen.setClipboardString(s);
         this.setStatus(EnumChatFormatting.GREEN + "Copied " + (guibutton == this.copyCodeButton ? "share code" : "session") + " to the clipboard.");
      } else if (guibutton == this.copyTokenButton) {
         GuiScreen.setClipboardString(this.account.getAccessToken());
         this.setStatus(EnumChatFormatting.GREEN + "Copied the access token to the clipboard.");
      } else if (guibutton == this.copyUuidButton) {
         GuiScreen.setClipboardString(this.account.getUuid().toString());
         this.setStatus(EnumChatFormatting.GREEN + "Copied the UUID to the clipboard.");
      }
   }

   private NetworkProfile networkProfile() {
      return this.altManager.getStorageManager().getNetworkProfile(this.account.getUuid());
   }

   /** Locks the account to the IP servers see from it now (its proxy's, if it has one), or lifts the lock. */
   private void toggleIpLock() {
      StorageManager storage = this.altManager.getStorageManager();
      NetworkProfile profile = this.networkProfile();
      if (profile.isIpLocked()) {
         storage.setNetworkProfile(this.account, profile.withLockedIp(null));
         this.setStatus(EnumChatFormatting.GREEN + "Unlocked. Any account can join from that IP again.");
         return;
      }
      ProxyConfig proxy = profile.getProxy();
      this.statusRenderer.setStatus("Checking which IP " + (proxy == null ? "you're on" : "the proxy uses") + "...", 10000);
      this.taskLock.execute(() -> {
         String ip;
         try {
            ip = PublicIpLookup.lookup(proxy);
         } catch (IOException failure) {
            this.setStatus(EnumChatFormatting.RED + failure.getMessage());
            return;
         }
         this.mc.addScheduledTask(() -> {
            UUID holder = IpLockPolicy.holderOf(storage.getIpLocks(), ip, this.account.getUuid());
            if (holder != null) {
               this.setStatus(EnumChatFormatting.RED + "That IP is already locked to " + storage.getNetworkProfile(holder).getUsername() + ".");
               return;
            }
            storage.setNetworkProfile(this.account, this.networkProfile().withLockedIp(ip));
            this.setStatus(EnumChatFormatting.GREEN + "Locked to " + (proxy == null ? "your" : "the proxy's") + " current IP. Other accounts can't join servers from it now.");
         });
      });
   }

   private void changeUsername() {
      this.taskLock.execute(this::setNewAccountUsername);
   }

   /** Mirrors OptiFine's in-game "Open Cape Editor": validate the session, join a one-time server id, open the link. */
   private void openCapeEditor() {
      if (this.capeEditorLink != null) {
         GuiScreen.setClipboardString(this.capeEditorLink);
         this.setStatus(EnumChatFormatting.GREEN + "Copied the cape editor link to the clipboard.");
         return;
      }
      this.taskLock.execute(() -> {
         LoginResult prepared = this.account.prepareSession(this.altManager.getStorageManager().isAutoRefreshSession(), false);
         if (!prepared.isSuccessfulLogin()) {
            this.setStatus(prepared.getResponseType().getDescription());
            return;
         }
         String link;
         try {
            link = this.altManager.getCapeService().createOptifineEditorLink(this.account);
         } catch (AuthenticationException failure) {
            this.altManager.getLogger().warn("OptiFine cape editor sign-in failed ({})", failure.getClass().getSimpleName());
            this.setStatus("Mojang rejected the session. Refresh the account and try again.");
            return;
         }
         this.mc.addScheduledTask(() -> {
            this.capeEditorLink = link;
            this.altManager.getCapeService().forgetOptifineCape(this.account.getUsername());
            if (dev.pugrilla.altmanager.account.BrowserAccount.openUrl(link)) {
               this.setStatus(EnumChatFormatting.GREEN + "Opened the OptiFine cape editor in your browser.");
            } else {
               GuiScreen.setClipboardString(link);
               this.setStatus("Could not open a browser. The editor link was copied instead.");
            }
         });
      });
   }

   private void setStatus(String s) {
      this.statusRenderer.setStatus(s, 4000);
   }

   protected void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.viewer.mouseReleased();
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      if (SecretText.mouseClicked(i, j, k)) {
         return;
      }
      if (this.twoPane && this.viewer.mouseClicked(i, j, k)) {
         return;
      }
      this.usernameField.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   private void back() {
      if (!this.taskLock.isLocked()) {
         this.mc.displayGuiScreen(this.previousScreen);
      }
   }

   public AltManager getAltManager() {
      return this.altManager;
   }

   public GuiScreen getLastScreen() {
      return this.previousScreen;
   }

   public AbstractAccount getAccount() {
      return this.account;
   }

   private void setNewAccountUsername() {
      switch (MinecraftServicesApi.getNameChangeStatus(this.getAccount().getAccessToken())) {
         case UNAUTHORIZED:
            this.setStatus("This session is invalid. Refresh it and try again.");
            return;
         case RATE_LIMITED:
            this.setStatus("Too many requests. Try again later.");
            return;
         case COOLDOWN:
            this.setStatus("This account is on name change cooldown.");
            return;
         case ERROR:
            this.setStatus("Could not check name change availability.");
            return;
         default:
            String s = this.usernameField.getText();
            int i = MinecraftServicesApi.setProfileName(this.account.getAccessToken(), s);
            switch (i) {
               case -1:
                  this.setStatus("Could not reach the name change service.");
                  break;
               case 200:
                  String previous = this.originalUsername;
                  this.mc.addScheduledTask(() -> {
                     this.account.setUsername(s);
                     this.originalUsername = s;
                     this.altManager.getStorageManager().setAutoSaveRequired();
                     this.altManager.getCapeService().forgetOptifineCape(previous);
                  });
                  this.setStatus(EnumChatFormatting.GREEN + "Username changed to " + s + ".");
                  break;
               case 401:
                  this.setStatus("This session is invalid. Refresh it and try again.");
                  break;
               case 403:
                  this.setStatus("That username is unavailable or not allowed.");
                  break;
               case 429:
                  this.setStatus("Too many requests. Try again later.");
                  break;
               default:
                  this.setStatus("Name change failed with HTTP " + i + ".");
            }
      }
   }
}
