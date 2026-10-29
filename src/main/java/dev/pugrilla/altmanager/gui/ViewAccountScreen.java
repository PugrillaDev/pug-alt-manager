package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.client.SessionController;
import dev.pugrilla.altmanager.network.HypixelBanHandler;
import dev.pugrilla.altmanager.skin.CapeService;
import dev.pugrilla.altmanager.skin.PlayerHeadCache;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;
import dev.pugrilla.altmanager.util.ColorUtils;

import com.mojang.authlib.exceptions.AuthenticationException;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class ViewAccountScreen extends GuiScreen {
   private static final int PREVIEW_SCALE = 2;
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private GuiTextField usernameField;
   private GuiButton setUsernameButton;
   private GuiButton refreshButton;
   private GuiButton banCheckButton;
   private GuiButton capeEditorButton;
   private GuiButton copySessionButton;
   private GuiButton copyTokenButton;
   private GuiButton copyCodeButton;
   private GuiButton copyUuidButton;
   private GuiButton skinSettingsButton;
   private GuiButton capesButton;
   private GuiButton clientsButton;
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
      int center = this.width / 2;
      int fieldLeft = center - 110;
      if (this.usernameField == null) {
         this.usernameField = new GuiTextField(0, this.fontRendererObj, 0, 44, 206, 20);
         this.usernameField.setMaxStringLength(16);
         this.usernameField.setText(this.originalUsername = this.account.getUsername());
      }

      this.usernameField.xPosition = fieldLeft;
      this.buttonList.clear();
      int left = center - 150;
      int middle = center - 49;
      int right = center + 52;
      int row = 114;
      this.buttonList.add(this.setUsernameButton = new GuiButton(0, left, row, 98, 20, "Set username"));
      this.buttonList.add(this.skinSettingsButton = new GuiButton(2, middle, row, 98, 20, "Skin settings"));
      this.buttonList.add(this.capesButton = new GuiButton(12, right, row, 98, 20, "Capes"));
      row += 24;
      this.buttonList.add(this.refreshButton = new GuiButton(5, left, row, 98, 20, "Refresh session"));
      this.buttonList.add(this.banCheckButton = new GuiButton(6, middle, row, 98, 20, "Hypixel ban check"));
      this.buttonList.add(this.capeEditorButton = new GuiButton(9, right, row, 98, 20, "OptiFine cape"));
      row += 24;
      this.buttonList.add(this.clientsButton = new GuiButton(13, left, row, 98, 20, "Clients"));
      this.buttonList.add(this.moveButton = new GuiButton(3, middle, row, 98, 20, "Move to..."));
      this.buttonList.add(this.copyUuidButton = new GuiButton(11, right, row, 98, 20, "Copy UUID"));
      row += 24;
      this.buttonList.add(this.copySessionButton = new GuiButton(7, left, row, 98, 20, "Copy session"));
      this.buttonList.add(this.copyTokenButton = new GuiButton(10, middle, row, 98, 20, "Copy token"));
      this.buttonList.add(this.copyCodeButton = new GuiButton(8, right, row, 98, 20, "Copy share code"));
      this.buttonList.add(this.backButton = new GuiButton(1, center - 100, this.height - 28, 98, 20, "Back"));
      this.buttonList.add(this.deleteButton = new GuiButton(4, center + 2, this.height - 28, 98, 20, EnumChatFormatting.RED + "Delete"));
      this.setVisibilityAndEnabled();
   }

   private void setVisibilityAndEnabled() {
      boolean busy = this.taskLock.isLocked() || this.altManager.getSessionController().isSwitching(this.account);
      this.setUsernameButton.enabled = !this.usernameField.getText().equals(this.originalUsername)
         && AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(this.usernameField.getText()).matches()
         && !busy;
      this.skinSettingsButton.enabled = this.backButton.enabled = this.deleteButton.enabled = this.moveButton.enabled = this.refreshButton.enabled = this.banCheckButton.enabled = this.capeEditorButton.enabled = this.capesButton.enabled = this.clientsButton.enabled = !busy;
      this.capeEditorButton.displayString = this.capeEditorLink == null ? "OptiFine cape" : "Copy cape link";
   }

   public void updateScreen() {
      this.setVisibilityAndEnabled();
      this.usernameField.updateCursorCounter();
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawDefaultBackground();
      int center = this.width / 2;
      this.drawCenteredString(this.fontRendererObj, this.account.getUsername(), center, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, this.account.getAccountType().getName() + " account" + EnumChatFormatting.DARK_GRAY + "  |  " + EnumChatFormatting.RESET + this.account.getUuid(), center, 20, ColorUtils.TEXT_SECONDARY);

      this.drawPreview(center - 150, 34);
      this.drawString(this.fontRendererObj, "Username " + EnumChatFormatting.DARK_GRAY + "(" + this.usernameField.getText().length() + "/16)", this.usernameField.xPosition, this.usernameField.yPosition - 11, ColorUtils.LABEL);
      this.usernameField.drawTextBox();
      this.drawDetails(this.usernameField.xPosition, this.usernameField.yPosition + 25);

      SessionController.Status sessionStatus = this.altManager.getSessionController().getStatus(this.account);
      if (sessionStatus != null) {
         int color = sessionStatus.isError() ? ColorUtils.ERROR : sessionStatus.isPending() ? ColorUtils.WARNING : ColorUtils.SUCCESS;
         this.drawCenteredString(this.fontRendererObj, sessionStatus.getMessage(), center, this.height - 40, color);
      } else {
         this.statusRenderer.draw(center, this.height - 40);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.capeEditorButton.isMouseOver()) {
         this.drawCreativeTabHoveringText(this.capeEditorLink == null
            ? "Signs this account in with Mojang and opens OptiFine's cape editor in your browser."
            : "Copies the last cape editor link again.", mouseX, mouseY);
      } else if (this.copyTokenButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Copies only the access token. Anyone holding it can play as this account until it expires.", mouseX, mouseY);
      } else if (this.copySessionButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Copies name:uuid:token. Paste it as a Session account to give someone temporary access.", mouseX, mouseY);
      } else if (this.copyCodeButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Copies the session as an obfuscated share code for the Session account paste button.", mouseX, mouseY);
      } else if (this.capesButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Shows every official cape this account owns and lets you choose which one to wear.", mouseX, mouseY);
      } else if (this.clientsButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Lunar, Badlion, Essential and LabyMod detection plus the Lunar locker, through the APIs set under Preferences > Integrations.", mouseX, mouseY);
      }
   }

   private void drawPreview(int x, int y) {
      PlayerHeadCache.Textures textures = this.altManager.getPlayerHeadCache().getTextures(this.account.getUuid(), this.account.getUsername());
      int previewWidth = PlayerSkinRenderer.frontWidth(PREVIEW_SCALE);
      int previewHeight = PlayerSkinRenderer.frontHeight(PREVIEW_SCALE);
      net.minecraft.client.gui.Gui.drawRect(x - 2, y - 2, x + previewWidth + 2, y + previewHeight + 2, ColorUtils.rgba(0, 0, 0, 90));
      PlayerSkinRenderer.drawFront(textures.getSkin(), textures.isSlim(), x, y, PREVIEW_SCALE);

      int capeScale = 2;
      int capeX = this.width / 2 + 104;
      this.drawCapeSlot(capeX, y, "Mojang", capeScale, textures.getCape() != null, textures.isResolved(), () -> PlayerSkinRenderer.drawCape(textures.getCape(), capeX, y + 7, capeScale));
      this.altManager.getMainScreen().drawSmallStringWithShadow("worn now", capeX - 2, y + 7 + 16 * capeScale + 3, ColorUtils.TEXT_MUTED);
      CapeService.OptifineCape optifine = this.altManager.getCapeService().getOptifineCape(this.account.getUsername());
      int optifineX = capeX + 10 * capeScale + 6;
      this.drawCapeSlot(optifineX, y, "OptiFine", capeScale, optifine != null && optifine.isAvailable(), true, () -> PlayerSkinRenderer.drawCape(optifine, optifineX, y + 7, capeScale));
   }

   private void drawCapeSlot(int x, int y, String label, int scale, boolean available, boolean resolved, Runnable draw) {
      this.altManager.getMainScreen().drawSmallStringWithShadow(label, x, y, ColorUtils.TEXT_SECONDARY);
      int width = 10 * scale;
      int height = 16 * scale;
      net.minecraft.client.gui.Gui.drawRect(x - 1, y + 6, x + width + 1, y + 7 + height + 1, ColorUtils.rgba(0, 0, 0, 90));
      if (available) {
         draw.run();
      } else {
         this.altManager.getMainScreen().drawSmallStringWithShadow(resolved ? "none" : "...", x + width / 2.0F - 5, y + 7 + height / 2.0F - 2, ColorUtils.TEXT_MUTED);
      }
   }

   private void drawDetails(int x, int y) {
      long now = System.currentTimeMillis();
      long expiry = this.account.getSessionExpiry();
      String session;
      int sessionColor = ColorUtils.TEXT_SECONDARY;
      if (this.account.getAccessToken() == null || this.account.getAccessToken().isEmpty()) {
         session = "No session token stored";
         sessionColor = ColorUtils.ERROR;
      } else if (expiry == -1L) {
         session = "Session token: expiry unknown";
      } else if (expiry <= now) {
         session = "Session token expired " + AltManagerUtils.formatRelativeTime(expiry, " ago") + (this.account.isRefreshable() ? " (refreshes on login)" : "");
         sessionColor = this.account.isRefreshable() ? ColorUtils.WARNING : ColorUtils.ERROR;
      } else {
         session = "Session token valid for " + AltManagerUtils.formatDurationShort(expiry - now);
         sessionColor = ColorUtils.SUCCESS;
      }
      long ban = this.account.getBanExpiry();
      String banText;
      int banColor;
      if (ban == HypixelBanHandler.PERMANENT_BAN) {
         banText = "Hypixel: permanently banned";
         banColor = ColorUtils.ERROR;
      } else if (ban > 0L && now < ban) {
         banText = "Hypixel: banned for " + AltManagerUtils.formatDurationShort(ban - now);
         banColor = ColorUtils.ERROR;
      } else if (ban == HypixelBanHandler.UNKNOWN) {
         banText = "Hypixel: not checked";
         banColor = ColorUtils.TEXT_SECONDARY;
      } else {
         banText = "Hypixel: not banned";
         banColor = ColorUtils.SUCCESS;
      }
      String[] lines = {
         session,
         banText,
         "Added " + AltManagerUtils.formatTimestamp(this.account.getCreationTime()) + " (" + AltManagerUtils.formatRelativeTime(this.account.getCreationTime(), " ago") + ")",
         this.account.getLastUsed() == 0L ? "Never used" : "Last used " + AltManagerUtils.formatRelativeTime(this.account.getLastUsed(), " ago")
      };
      int[] colors = {sessionColor, banColor, ColorUtils.TEXT_SECONDARY, ColorUtils.TEXT_SECONDARY};
      for (int i = 0; i < lines.length; i++) {
         this.fontRendererObj.drawStringWithShadow(this.fontRendererObj.trimStringToWidth(lines[i], 206), x, y + i * 10, colors[i]);
      }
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
      } else if (guibutton == this.clientsButton) {
         this.mc.displayGuiScreen(new ClientStatusScreen(this.altManager, this, this.account));
      } else if (guibutton == this.setUsernameButton) {
         this.changeUsername();
      } else if (guibutton == this.deleteButton) {
         this.mc.displayGuiScreen(new GuiYesNo((confirmed, id) -> {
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

   protected void mouseClicked(int i, int j, int k) throws IOException {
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
