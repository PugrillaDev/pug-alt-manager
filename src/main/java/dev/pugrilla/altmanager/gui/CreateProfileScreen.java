package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;

import java.io.IOException;
import java.util.UUID;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
public final class CreateProfileScreen extends GuiScreen {
   private final GuiScreen previousScreen;
   private final AltManager altManager;
   private final AbstractAccount account;
   private final AccountRepository repository;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private GuiTextField usernameField;
   private GuiButton createProfileButton;
   private GuiButton backButton;
   private boolean creationSubmitted;

   public CreateProfileScreen(GuiScreen guiscreen, AltManager altmanager, AbstractAccount AbstractAccount, AccountRepository AccountRepository) {
      this.previousScreen = guiscreen;
      this.altManager = altmanager;
      this.account = AbstractAccount;
      this.taskLock = new AsyncTaskLock(altmanager, throwable -> this.statusRenderer.setStatus("An error occurred, please check console", 1500));
      this.repository = AccountRepository;
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      this.buttonList.clear();
      Keyboard.enableRepeatEvents(true);
      int left = UiPage.left(this, 420);
      int right = left + UiPage.width(this, 420);
      int top = UiPage.CONTENT_TOP;
      this.usernameField = new GuiTextField(0, this.fontRendererObj, left + 14, top + 58, right - left - 28, 20);
      this.usernameField.setMaxStringLength(16);
      this.buttonList.add(this.createProfileButton = new UiButton(2, right - 14 - 130, top + 92, 130, 20, "Create profile").primary());
      this.createProfileButton.enabled = false;
      this.buttonList.add(this.backButton = UiPage.backButton(1, this));
      super.initGui();
   }

   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
   }

   public void updateScreen() {
      this.setButtons();
      this.usernameField.updateCursorCounter();
      super.updateScreen();
   }

   public void drawScreen(int i, int j, float f) {
      UiPage.chrome(this, null, "Create profile");
      int left = UiPage.left(this, 420);
      int right = left + UiPage.width(this, 420);
      int top = UiPage.CONTENT_TOP;
      UiPage.card(left, top, right, top + 126, "Choose a username", "This Microsoft account has no Minecraft profile yet.");
      UiPage.label("Username", left + 14, this.usernameField.yPosition - 12);
      Ui.field(this.usernameField, "3 to 16 letters, digits or _");
      super.drawScreen(i, j, f);
      this.statusRenderer.drawFooter(this.width / 2, top + 140, right - left);
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      this.usernameField.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (i == 1) {
         this.back();
      } else {
         this.usernameField.textboxKeyTyped(c0, i);
      }
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton.id == 1) {
         this.back();
      } else if (guibutton.id == 2) {
         this.creationSubmitted = true;
         String requestedUsername = this.usernameField.getText();
         this.taskLock.execute(() -> {
            try {
               String username = requestedUsername;
               int responseCode = MinecraftServicesApi.createProfile(this.account.getAccessToken(), username);
               switch (responseCode) {
                  case 200:
                     UUID uuid;
                     try {
                        uuid = AltManagerUtils.parseUuid(MinecraftServicesApi.getUuidForUsername(username));
                     } catch (IOException exception) {
                        this.statusRenderer.setStatus("Failed to get UUID. Try adding the account again.", 1500);
                        return;
                     }

                     if (uuid == null) {
                        this.statusRenderer.setStatus("Could not resolve the new profile. Try adding the account again.", 3000);
                        return;
                     }
                     this.mc.addScheduledTask(() -> {
                        this.account.setUsername(username);
                        this.account.setUuid(uuid);
                        this.repository.addAccount(this.account);
                        this.altManager.getStorageManager().setAutoSaveRequired();
                        this.back();
                     });
                     break;
                  case 400:
                     this.statusRenderer.setStatus("This username is invalid, or something went wrong.", 1000);
                     break;
                  case 401:
                     this.statusRenderer.setStatus("Unauthorized, try again later.", 1000);
                     break;
                  case 429:
                     this.statusRenderer.setStatus("Too many requests, change your IP address or try again later.", 1000);
                     break;
                  default:
                     this.statusRenderer.setStatus("Error creating profile: " + responseCode, 1000);
               }
            } finally {
               this.mc.addScheduledTask(() -> this.creationSubmitted = false);
            }
         });
      }

      this.setButtons();
   }

   private void setButtons() {
      boolean flag = !this.taskLock.isLocked();
      this.createProfileButton.enabled = !this.creationSubmitted
         && flag
         && this.usernameField.getText().length() >= 3
         && AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(this.usernameField.getText()).matches();
      this.usernameField.setEnabled(!this.creationSubmitted && flag);
      this.backButton.enabled = flag;
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
   }
}
