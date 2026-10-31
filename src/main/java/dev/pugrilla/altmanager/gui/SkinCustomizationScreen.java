package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.skin.PlayerHeadCache;
import dev.pugrilla.altmanager.skin.RandomSkinProvider;
import dev.pugrilla.altmanager.skin.SkinData;
import dev.pugrilla.altmanager.skin.SkinVariant;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;
import dev.pugrilla.altmanager.util.ColorUtils;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import dev.pugrilla.jnafilechooser.api.WindowsFileChooser;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class SkinCustomizationScreen extends GuiScreen {
   private static final int PREVIEW_SCALE = 4;
   private static final int PAGE_WIDTH = 640;
   private static final int PREVIEW_CARD = 200;
   private int formLeft;
   private int formBottom;
   private final SkinViewer viewer = new SkinViewer();
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private final AltManager altManager;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private boolean fileMode = true;
   private GuiTextField inputField;
   private GuiButton randomButton;
   private GuiButton updateButton;
   private GuiButton confirmButton;
   private GuiButton browseButton;
   private GuiButton variantButton;
   private GuiButton inputTypeButton;

   public SkinCustomizationScreen(GuiScreen guiscreen, AbstractAccount AbstractAccount, AltManager altmanager) {
      this.previousScreen = guiscreen;
      this.account = AbstractAccount;
      this.altManager = altmanager;
      this.taskLock = new AsyncTaskLock(altmanager, throwable -> this.statusRenderer.setStatus("Something went wrong. Check the log for details.", 5000));
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      if (this.inputField == null) {
         this.inputField = new GuiTextField(0, this.fontRendererObj, 0, 0, 200, 20);
         this.inputField.setMaxStringLength(1000);
         this.inputField.setText(this.altManager.getStorageManager().getLastSkinFilePath());
         this.inputField.setFocused(true);
      }

      this.buttonList.clear();
      this.buttonList.add(this.confirmButton = UiPage.backButton(2, this));
      this.buttonList.add(this.inputTypeButton = new UiRow(5, "Source", "Upload a PNG file or copy another player")
         .withIcon(Ui.Icon.ARROW_RIGHT).withValue(() -> this.fileMode ? "PNG file" : "Player"));
      this.buttonList.add(this.variantButton = new UiRow(4, "Arm model", "Classic arms are 4 pixels wide, slim are 3")
         .withIcon(Ui.Icon.USER).withValue(() -> this.altManager.getStorageManager().getSkinVariant().getName()));
      this.buttonList.add(this.updateButton = new UiButton(1, 0, 0, 110, 20, "Upload skin").primary());
      this.buttonList.add(this.randomButton = new UiButton(0, 0, 0, 110, 20, "Random skin").ghost().icon(Ui.Icon.SORT));
      this.buttonList.add(this.browseButton = new UiButton(3, 0, 0, 60, 20, "Browse"));
      int left = UiPage.left(this, PAGE_WIDTH);
      int right = left + UiPage.width(this, PAGE_WIDTH);
      this.formLeft = left + PREVIEW_CARD + 10;
      int top = UiPage.CONTENT_TOP;
      int rowsBottom = UiPage.stack(java.util.Arrays.asList(this.inputTypeButton, this.variantButton), this.formLeft, right, top + UiPage.CARD_TITLE);
      this.inputField.xPosition = this.formLeft + 14;
      this.inputField.yPosition = rowsBottom + 24;
      this.inputField.width = right - this.formLeft - 28 - 66;
      this.inputField.height = 20;
      this.browseButton.xPosition = right - 14 - 60;
      this.browseButton.yPosition = this.inputField.yPosition;
      this.updateButton.xPosition = right - 14 - 110;
      this.updateButton.yPosition = this.inputField.yPosition + 34;
      this.randomButton.xPosition = this.formLeft + 10;
      this.randomButton.yPosition = this.updateButton.yPosition;
      this.formBottom = this.updateButton.yPosition + 34;
      this.setButtonStates();
   }

   private void setButtonStates() {
      boolean busy = this.taskLock.isLocked();
      this.variantButton.displayString = "Model: " + EnumChatFormatting.GRAY + this.altManager.getStorageManager().getSkinVariant().getName();
      this.inputTypeButton.displayString = "Source: " + EnumChatFormatting.GRAY + (this.fileMode ? "PNG file" : "Player");
      this.inputField.setEnabled(this.browseButton.enabled = !busy);
      this.confirmButton.enabled = !busy;
      this.randomButton.enabled = !busy;
      this.updateButton.displayString = this.fileMode ? "Upload skin" : "Copy skin";
      this.updateButton.enabled = !busy
         && this.inputField.getText().length() > 1
         && (this.fileMode || AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(this.inputField.getText()).matches());
      this.browseButton.visible = this.fileMode;
   }

   protected void keyTyped(char c0, int i) throws IOException {
      if (this.inputField.textboxKeyTyped(c0, i)) {
         this.setButtonStates();
      } else if (i == Keyboard.KEY_RETURN && this.updateButton.enabled) {
         this.actionPerformed(this.updateButton);
      } else if (i == Keyboard.KEY_ESCAPE && this.confirmButton.enabled) {
         this.back();
      }
   }

   public void drawScreen(int i, int j, float f) {
      UiPage.chrome(this, this.account.getUsername(), "Skin");
      int left = UiPage.left(this, PAGE_WIDTH);
      int right = left + UiPage.width(this, PAGE_WIDTH);
      int top = UiPage.CONTENT_TOP;
      int previewBottom = Math.min(this.height - 12, top + 230);
      UiPage.card(left, top, left + PREVIEW_CARD, previewBottom, "Current skin", null);
      PlayerHeadCache.Textures textures = this.altManager.getPlayerHeadCache().getTextures(this.account.getUuid(), this.account.getUsername());
      this.viewer.draw(left + 14, top + 30, left + PREVIEW_CARD - 14, previewBottom - 14, textures.getSkin(), textures.isSlim(),
         SkinViewer.capeFor(textures, this.altManager.getCapeService().getOptifineCape(this.account.getUsername())), i, j);
      UiPage.card(this.formLeft, top, right, this.formBottom, "Change skin", null);
      UiPage.label(this.fileMode ? "Skin PNG file" : "Player name", this.inputField.xPosition, this.inputField.yPosition - 12);
      Ui.field(this.inputField, this.fileMode ? "C:\\path\\to\\skin.png" : "Notch");
      super.drawScreen(i, j, f);
      this.statusRenderer.drawFooter(this.width / 2, this.height - 24, this.width - 40);
      if (this.randomButton.isMouseOver()) {
         Ui.tooltip(this, "Applies a random skin from NovaSkin.", i, j);
      }
   }

   public void updateScreen() {
      this.inputField.updateCursorCounter();
      this.setButtonStates();
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      if (this.viewer.mouseClicked(i, j, k)) {
         return;
      }
      this.inputField.mouseClicked(i, j, k);
      super.mouseClicked(i, j, k);
   }

   protected void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.viewer.mouseReleased();
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.confirmButton) {
         this.back();
      } else {
         if (guibutton == this.browseButton) {
            this.altManager.getThreadPool().execute(() -> {
               WindowsFileChooser chooser = new WindowsFileChooser(this.altManager.getStorageManager().getLastSkinFilePath());
               chooser.setMultiSelectionEnabled(false);
               chooser.setTitle("Select Skin File");
               chooser.showOpenDialog(null);
               File[] files = chooser.getSelectedFiles();
               if (files.length > 0) {
                  String path = files[0].getAbsolutePath();
                  this.mc.addScheduledTask(() -> {
                     this.inputField.setText(path);
                     this.altManager.getStorageManager().setLastSkinFilePath(path);
                  });
               }
            });
         } else if (guibutton == this.variantButton) {
            this.altManager
               .getStorageManager()
               .setSkinVariant(SkinVariant.values()[(this.altManager.getStorageManager().getSkinVariant().ordinal() + 1) % SkinVariant.values().length]);
         } else if (guibutton == this.updateButton) {
            if (this.fileMode) {
               this.taskLock.execute(this::setSkinFromFile);
            } else {
               this.taskLock.execute(this::setSkinFromAccount);
            }
         } else if (guibutton == this.randomButton) {
            this.taskLock.execute(this::setRandomSkin);
         } else if (guibutton == this.inputTypeButton) {
            if (this.fileMode) {
               this.altManager.getStorageManager().setLastSkinFilePath(this.inputField.getText());
            }

            this.fileMode = !this.fileMode;
            this.inputField.setText(this.fileMode ? this.altManager.getStorageManager().getLastSkinFilePath() : "");
         }

         this.setButtonStates();
      }
   }

   private void setSkinFromAccount() {
      String s = this.inputField.getText();

      UUID uuid;
      try {
         uuid = Objects.requireNonNull(AltManagerUtils.parseUuid(MinecraftServicesApi.getUuidForUsername(s)));
      } catch (Throwable throwable) {
         this.setStatus("No player named " + s + " was found.");
         return;
      }

      GameProfile gameprofile = this.mc.getSessionService().fillProfileProperties(new GameProfile(uuid, s), true);
      Map<Type, MinecraftProfileTexture> map = this.mc.getSessionService().getTextures(gameprofile, false);
      MinecraftProfileTexture minecraftprofiletexture = map.get(Type.SKIN);
      if (minecraftprofiletexture == null) {
         this.setStatus(s + " uses the default skin, so there is nothing to copy.");
         return;
      }
      String s1 = minecraftprofiletexture.getMetadata("model");
      SkinVariant skinVariant = s1 == null ? SkinVariant.CLASSIC : (s1.equalsIgnoreCase("slim") ? SkinVariant.SLIM : SkinVariant.CLASSIC);
      this.setStatusFromResponseCode(MinecraftServicesApi.setSkinFromUrl(this.account.getAccessToken(), minecraftprofiletexture.getUrl(), skinVariant));
   }

   private void setSkinFromFile() {
      File file1 = new File(this.inputField.getText());

      byte[] abyte;
      try {
         abyte = Files.readAllBytes(file1.toPath());
         if (abyte.length < 16) {
            throw new IOException("Skin file too small");
         }
      } catch (Throwable throwable) {
         this.altManager.getLogger().warn("Failed to load skin from file", throwable);
         this.setStatus("Could not read the skin file: " + Objects.requireNonNull(throwable.getMessage(), "No Message"));
         return;
      }

      this.setStatusFromResponseCode(MinecraftServicesApi.setSkinFromFile(this.account.getAccessToken(), abyte, file1, this.altManager.getStorageManager().getSkinVariant()));
   }

   private void setRandomSkin() {
      SkinData SkinData = RandomSkinProvider.getRandomSkin();
      if (SkinData == null) {
         this.setStatus("Could not fetch a random skin.");
      } else {
         this.setStatusFromResponseCode(MinecraftServicesApi.setSkinFromUrl(this.account.getAccessToken(), SkinData.getSkinUrl(), SkinVariant.fromApiName(SkinData.getVariant())));
      }
   }

   private void setStatusFromResponseCode(int i) {
      switch (i) {
         case -1:
            this.setStatus("Could not reach the skin service.");
            break;
         case 200:
            this.setStatus(EnumChatFormatting.GREEN + "Skin updated. The preview refreshes in a moment.");
            this.altManager.getThreadPool().execute(() -> {
               try {
                  Thread.sleep(1500L);
               } catch (InterruptedException ignored) {
               }

               this.mc.addScheduledTask(this.account::resetSkin);
            });
            break;
         case 400:
            this.setStatus("The skin service rejected the request. Is the file a valid 64x64 PNG?");
            break;
         case 401:
            this.setStatus("This session is invalid. Refresh the account and try again.");
            break;
         case 403:
            this.setStatus("This skin is not allowed.");
            break;
         case 429:
            this.setStatus("Too many requests. Try again later.");
            break;
         default:
            this.setStatus("Skin update failed with HTTP " + i + ".");
      }
   }

   private void setStatus(String s) {
      this.statusRenderer.setStatus(s, 4000);
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
      if (this.fileMode) {
         this.altManager.getStorageManager().setLastSkinFilePath(this.inputField.getText());
      }
   }
}
