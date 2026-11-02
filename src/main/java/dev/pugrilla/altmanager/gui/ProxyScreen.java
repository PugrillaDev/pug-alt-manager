package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.network.IpLockPolicy;
import dev.pugrilla.altmanager.network.NetworkProfile;
import dev.pugrilla.altmanager.network.ProxyConfig;
import dev.pugrilla.altmanager.network.PublicIpLookup;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.AsyncTaskLock;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

/** Sets the SOCKS5 or HTTP proxy one account's server connections go through. */
public final class ProxyScreen extends GuiScreen {
   private static final int FORM_WIDTH = 460;
   private static final int CARD_HEIGHT = 244;
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private final StorageManager storage;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private ProxyConfig.Type type;
   private GuiTextField hostField;
   private GuiTextField portField;
   private GuiTextField usernameField;
   private GuiTextField passwordField;
   private List<GuiTextField> fields;
   private UiRow typeRow;
   private GuiButton pasteButton;
   private GuiButton removeButton;
   private GuiButton testButton;
   private GuiButton saveButton;
   private GuiButton backButton;
   private String testedIp;

   public ProxyScreen(AltManager altManager, GuiScreen previousScreen, AbstractAccount account) {
      this.altManager = altManager;
      this.previousScreen = previousScreen;
      this.account = account;
      this.storage = altManager.getStorageManager();
      this.taskLock = new AsyncTaskLock(altManager, throwable -> this.statusRenderer.setStatus("Something went wrong. Check the log for details.", 5000));
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      Keyboard.enableRepeatEvents(true);
      if (this.hostField == null) {
         ProxyConfig saved = this.storage.getNetworkProfile(this.account.getUuid()).getProxy();
         this.type = saved == null ? ProxyConfig.Type.SOCKS5 : saved.getType();
         this.hostField = field(253, saved == null ? "" : saved.getHost());
         this.portField = field(5, saved == null ? "" : String.valueOf(saved.getPort()));
         this.usernameField = field(255, saved == null ? "" : saved.getUsername());
         this.passwordField = field(255, saved == null ? "" : saved.getPassword());
         this.fields = Arrays.asList(this.hostField, this.portField, this.usernameField, this.passwordField);
         this.hostField.setFocused(saved == null);
      }
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      int top = UiPage.CONTENT_TOP;
      int inner = right - left - 28;
      this.buttonList.clear();
      this.buttonList.add(this.backButton = UiPage.backButton(1, this));
      this.buttonList.add(this.typeRow = new UiRow(2, "Protocol", "SOCKS5 suits most providers; HTTP uses CONNECT tunnels")
         .withIcon(Ui.Icon.SLIDERS).withValue(() -> this.type.getLabel()).first());
      this.typeRow.place(left, top + UiPage.CARD_TITLE_WITH_DESCRIPTION, right - left);

      int hostTop = top + UiPage.CARD_TITLE_WITH_DESCRIPTION + UiRow.HEIGHT + 24;
      int portWidth = 64;
      int pasteWidth = 56;
      this.hostField.xPosition = left + 14;
      this.hostField.width = inner - portWidth - pasteWidth - 16;
      this.portField.xPosition = this.hostField.xPosition + this.hostField.width + 8;
      this.portField.width = portWidth;
      this.buttonList.add(this.pasteButton = new UiButton(3, this.portField.xPosition + portWidth + 8, hostTop, pasteWidth, 20, "Paste"));
      this.hostField.yPosition = this.portField.yPosition = hostTop;

      int credentialsTop = hostTop + 46;
      int half = (inner - 8) / 2;
      this.usernameField.xPosition = left + 14;
      this.usernameField.width = half;
      this.passwordField.xPosition = left + 14 + half + 8;
      this.passwordField.width = inner - half - 8;
      this.usernameField.yPosition = this.passwordField.yPosition = credentialsTop;

      int buttonsTop = top + CARD_HEIGHT - 34;
      this.buttonList.add(this.saveButton = new UiButton(4, right - 14 - 90, buttonsTop, 90, 20, "Save").primary().icon(Ui.Icon.CHECK));
      this.buttonList.add(this.testButton = new UiButton(5, right - 14 - 90 - 8 - 70, buttonsTop, 70, 20, "Test"));
      this.buttonList.add(this.removeButton = new UiButton(6, left + 14, buttonsTop, 120, 20, "Remove proxy").danger().icon(Ui.Icon.TRASH));
      this.updateButtons();
   }

   private static GuiTextField field(int maxLength, String text) {
      GuiTextField field = new GuiTextField(0, Ui.font(), 0, 0, 100, 20);
      field.setMaxStringLength(maxLength);
      field.setText(text);
      return field;
   }

   private void updateButtons() {
      boolean busy = this.taskLock.isLocked();
      boolean valid = this.readForm() != null;
      this.saveButton.enabled = valid && !busy;
      this.testButton.enabled = valid && !busy;
      this.removeButton.visible = this.storage.getNetworkProfile(this.account.getUuid()).getProxy() != null;
      this.removeButton.enabled = !busy;
   }

   /** The proxy the form describes, or null while it is incomplete. */
   private ProxyConfig readForm() {
      String host = this.hostField.getText().trim();
      String port = this.portField.getText().trim();
      if (host.isEmpty() || port.isEmpty() || host.indexOf(' ') >= 0) {
         return null;
      }
      try {
         return new ProxyConfig(this.type, host, Integer.parseInt(port), this.usernameField.getText(), this.passwordField.getText());
      } catch (IllegalArgumentException invalid) {
         return null;
      }
   }

   public void updateScreen() {
      for (GuiTextField field : this.fields) {
         field.updateCursorCounter();
      }
      this.updateButtons();
   }

   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiPage.chrome(this, this.account.getUsername(), "Proxy");
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      int top = UiPage.CONTENT_TOP;
      UiPage.card(left, top, right, top + CARD_HEIGHT, "Proxy for " + this.account.getUsername(),
         "Servers see the proxy's IP when this account joins. Sign-in and skins stay direct.");
      UiPage.label("Host", this.hostField.xPosition, this.hostField.yPosition - 12);
      UiPage.label("Port", this.portField.xPosition, this.portField.yPosition - 12);
      Ui.field(this.hostField, "proxy.example.com");
      Ui.field(this.portField, "1080");
      UiPage.label("Username", this.usernameField.xPosition, this.usernameField.yPosition - 12);
      Ui.textRight("optional", this.usernameField.xPosition + this.usernameField.width, this.usernameField.yPosition - 12, Ui.DIM);
      UiPage.label("Password", this.passwordField.xPosition, this.passwordField.yPosition - 12);
      Ui.textRight("optional", right - 14, this.passwordField.yPosition - 12, Ui.DIM);
      Ui.field(this.usernameField, "Username");
      Ui.field(this.passwordField, "Password", true);

      NetworkProfile profile = this.storage.getNetworkProfile(this.account.getUuid());
      float noteY = this.usernameField.yPosition + 30;
      String note = profile.isIpLocked()
         ? "This account is IP locked. Relock it if this proxy exits from another IP."
         : "Paste reads host:port, host:port:user:pass or user:pass@host:port.";
      Ui.icon(profile.isIpLocked() ? Ui.Icon.LOCK : Ui.Icon.CHECK, left + 14, noteY - 1, 9, Ui.DIM);
      Ui.text(Ui.fit(note, right - left - 41), left + 27, noteY, Ui.DIM);
      if (this.testedIp != null) {
         Ui.icon(Ui.Icon.GLOBE, left + 14, noteY + 13, 9, Ui.DIM);
         String label = "Servers will see";
         Ui.text(label, left + 27, noteY + 14, Ui.DIM);
         SecretText.draw(this.testedIp, left + 27 + Ui.width(label) + 6, noteY + 14, Ui.SUCCESS);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
      this.statusRenderer.drawFooter(this.width / 2, this.height - 24, this.width - 40);
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_TAB) {
         int focused = 0;
         for (int i = 0; i < this.fields.size(); i++) {
            if (this.fields.get(i).isFocused()) {
               focused = i;
            }
            this.fields.get(i).setFocused(false);
         }
         int step = GuiScreen.isShiftKeyDown() ? this.fields.size() - 1 : 1;
         this.fields.get((focused + step) % this.fields.size()).setFocused(true);
         return;
      }
      if (keyCode == Keyboard.KEY_ESCAPE) {
         this.back();
         return;
      }
      if (keyCode == Keyboard.KEY_RETURN) {
         if (this.saveButton.enabled) {
            this.save();
         }
         return;
      }
      if (this.portField.isFocused() && typedChar >= ' ' && !Character.isDigit(typedChar) && !GuiScreen.isKeyComboCtrlV(keyCode)) {
         return;
      }
      for (GuiTextField field : this.fields) {
         if (field.textboxKeyTyped(typedChar, keyCode)) {
            break;
         }
      }
      if (this.portField.getText().matches(".*\\D.*")) {
         this.portField.setText(this.portField.getText().replaceAll("\\D", ""));
      }
      this.updateButtons();
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
      if (SecretText.mouseClicked(mouseX, mouseY, button)) {
         return;
      }
      for (GuiTextField field : this.fields) {
         field.mouseClicked(mouseX, mouseY, button);
      }
      super.mouseClicked(mouseX, mouseY, button);
   }

   protected void actionPerformed(GuiButton button) throws IOException {
      if (button == this.backButton) {
         this.back();
      } else if (button == this.typeRow) {
         this.type = this.type.next();
      } else if (button == this.pasteButton) {
         this.paste();
      } else if (button == this.testButton) {
         this.test();
      } else if (button == this.saveButton) {
         this.save();
      } else if (button == this.removeButton) {
         this.storage.setNetworkProfile(this.account, this.storage.getNetworkProfile(this.account.getUuid()).withProxy(null));
         this.back();
      }
      this.updateButtons();
   }

   private void paste() {
      ProxyConfig pasted = ProxyConfig.parse(GuiScreen.getClipboardString(), this.type);
      if (pasted == null) {
         this.statusRenderer.setStatus("The clipboard does not hold a proxy like host:port or host:port:user:pass.", 4000);
         return;
      }
      this.type = pasted.getType();
      this.hostField.setText(pasted.getHost());
      this.portField.setText(String.valueOf(pasted.getPort()));
      this.usernameField.setText(pasted.getUsername());
      this.passwordField.setText(pasted.getPassword());
      this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Filled in the proxy from the clipboard.", 2500);
   }

   /** Opens a tunnel to an IP echo service through the proxy and reports the IP servers would see. */
   private void test() {
      ProxyConfig proxy = this.readForm();
      if (proxy == null) {
         return;
      }
      this.testedIp = null;
      this.statusRenderer.setStatus("Testing the proxy...", 10000);
      this.taskLock.execute(() -> {
         String ip;
         try {
            ip = PublicIpLookup.lookup(proxy);
         } catch (IOException failure) {
            this.statusRenderer.setStatus(EnumChatFormatting.RED + failure.getMessage(), 6000);
            return;
         }
         this.mc.addScheduledTask(() -> {
            this.testedIp = ip;
            UUID holder = IpLockPolicy.holderOf(this.storage.getIpLocks(), ip, this.account.getUuid());
            if (holder != null) {
               this.statusRenderer.setStatus(EnumChatFormatting.YELLOW + "Works, but its IP is locked to "
                  + this.storage.getNetworkProfile(holder).getUsername() + ", so " + this.account.getUsername() + " can't join with it.", 7000);
            } else {
               this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Proxy works.", 4000);
            }
         });
      });
   }

   private void save() {
      ProxyConfig proxy = this.readForm();
      if (proxy == null) {
         return;
      }
      this.storage.setNetworkProfile(this.account, this.storage.getNetworkProfile(this.account.getUuid()).withProxy(proxy));
      this.back();
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
   }
}
