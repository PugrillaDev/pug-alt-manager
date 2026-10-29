package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.lunar.IntegrationApi;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

/** URLs and keys for the optional companion services. Values save as you type and stay on this computer. */
public final class IntegrationsScreen extends GuiScreen {
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private GuiTextField statusUrlField;
   private GuiTextField statusKeyField;
   private GuiTextField lockerUrlField;
   private GuiTextField lockerKeyField;
   private GuiButton doneButton;
   private GuiButton resetButton;

   public IntegrationsScreen(AltManager altManager, GuiScreen previousScreen) {
      this.altManager = altManager;
      this.previousScreen = previousScreen;
   }

   public void initGui() {
      StorageManager storage = this.altManager.getStorageManager();
      int left = this.width / 2 - 110;
      if (this.statusUrlField == null) {
         this.statusUrlField = this.field(0, storage.getClientStatusApiUrl());
         this.statusKeyField = this.field(1, storage.getClientStatusApiKey());
         this.lockerUrlField = this.field(2, storage.getLunarLockerApiUrl());
         this.lockerKeyField = this.field(3, storage.getLunarLockerApiKey());
         this.statusUrlField.setFocused(true);
      }
      this.statusUrlField.xPosition = left;
      this.statusUrlField.yPosition = 46;
      this.statusKeyField.xPosition = left;
      this.statusKeyField.yPosition = 80;
      this.lockerUrlField.xPosition = left;
      this.lockerUrlField.yPosition = 124;
      this.lockerKeyField.xPosition = left;
      this.lockerKeyField.yPosition = 158;
      this.buttonList.clear();
      this.buttonList.add(this.doneButton = new GuiButton(0, this.width / 2 - 100, this.height - 28, 98, 20, "Done"));
      this.buttonList.add(this.resetButton = new GuiButton(1, this.width / 2 + 2, this.height - 28, 98, 20, "Default URLs"));
   }

   private GuiTextField field(int id, String text) {
      GuiTextField field = new GuiTextField(id, this.fontRendererObj, 0, 0, 220, 20);
      field.setMaxStringLength(512);
      field.setText(text == null ? "" : text);
      return field;
   }

   private List<GuiTextField> fields() {
      return Arrays.asList(this.statusUrlField, this.statusKeyField, this.lockerUrlField, this.lockerKeyField);
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawDefaultBackground();
      int center = this.width / 2;
      int left = center - 110;
      this.drawCenteredString(this.fontRendererObj, "Integrations", center, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, "Optional services for the Clients screen. Keys are stored with your account data on this computer.", center, 20, ColorUtils.TEXT_SECONDARY);

      this.drawString(this.fontRendererObj, "Client status API " + EnumChatFormatting.DARK_GRAY + "Lunar, Badlion, Essential and LabyMod detection", left, 35, ColorUtils.LABEL);
      this.statusUrlField.drawTextBox();
      this.drawString(this.fontRendererObj, "API key " + EnumChatFormatting.DARK_GRAY + "sent as the api-key header", left, 69, ColorUtils.LABEL);
      this.statusKeyField.drawTextBox();

      this.drawString(this.fontRendererObj, "Lunar locker API " + EnumChatFormatting.DARK_GRAY + "your LunarWebsocket server, owned cosmetics", left, 113, ColorUtils.LABEL);
      this.lockerUrlField.drawTextBox();
      this.drawString(this.fontRendererObj, "API key " + EnumChatFormatting.DARK_GRAY + "the apiKey from its config.json", left, 147, ColorUtils.LABEL);
      this.lockerKeyField.drawTextBox();

      String warning = this.validationMessage();
      if (warning != null) {
         this.drawCenteredString(this.fontRendererObj, warning, center, this.height - 42, ColorUtils.WARNING);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.lockerKeyField.isFocused() || this.lockerUrlField.isFocused()) {
         if (mouseY >= 113 && mouseY <= 178 && mouseX >= left && mouseX <= left + 220) {
            this.drawCreativeTabHoveringText("The locker lookup sends the account's Minecraft access token to this server so it can sign in to Lunar. Only point it at a server you run.", mouseX, mouseY);
         }
      }
   }

   private String validationMessage() {
      for (GuiTextField urlField : Arrays.asList(this.statusUrlField, this.lockerUrlField)) {
         String text = urlField.getText().trim();
         if (!text.isEmpty()) {
            try {
               IntegrationApi.normalizeBaseUrl(text);
            } catch (IOException invalid) {
               return (urlField == this.statusUrlField ? "Client status API: " : "Lunar locker API: ") + invalid.getMessage();
            }
         }
      }
      return null;
   }

   public void updateScreen() {
      for (GuiTextField field : this.fields()) {
         field.updateCursorCounter();
      }
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_TAB) {
         List<GuiTextField> fields = this.fields();
         int focused = 0;
         for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).isFocused()) {
               focused = i;
            }
         }
         int next = (focused + (isShiftKeyDown() ? fields.size() - 1 : 1)) % fields.size();
         for (int i = 0; i < fields.size(); i++) {
            fields.get(i).setFocused(i == next);
         }
         return;
      }
      for (GuiTextField field : this.fields()) {
         if (field.textboxKeyTyped(typedChar, keyCode)) {
            this.save();
            return;
         }
      }
      if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
         this.close();
      }
   }

   private void save() {
      StorageManager storage = this.altManager.getStorageManager();
      storage.setClientStatusApiUrl(this.statusUrlField.getText().trim());
      storage.setClientStatusApiKey(this.statusKeyField.getText().trim());
      storage.setLunarLockerApiUrl(this.lockerUrlField.getText().trim());
      storage.setLunarLockerApiKey(this.lockerKeyField.getText().trim());
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
      for (GuiTextField field : this.fields()) {
         field.mouseClicked(mouseX, mouseY, button);
      }
      super.mouseClicked(mouseX, mouseY, button);
   }

   protected void actionPerformed(GuiButton button) throws IOException {
      if (button == this.doneButton) {
         this.close();
      } else if (button == this.resetButton) {
         this.statusUrlField.setText(IntegrationApi.DEFAULT_CLIENT_STATUS_URL);
         this.lockerUrlField.setText(IntegrationApi.DEFAULT_LUNAR_LOCKER_URL);
         this.save();
      }
   }

   private void close() {
      this.save();
      this.mc.displayGuiScreen(this.previousScreen);
   }

   public void onGuiClosed() {
      this.save();
   }
}
