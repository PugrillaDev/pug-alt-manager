package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.account.AccountType;
import dev.pugrilla.altmanager.account.BrowserAccount;
import dev.pugrilla.altmanager.account.CookieAccount;
import dev.pugrilla.altmanager.account.CredentialsAccount;
import dev.pugrilla.altmanager.account.LoginResponseType;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.account.SessionAccount;
import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;
import dev.pugrilla.altmanager.util.IOUtils;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import dev.pugrilla.jnafilechooser.api.WindowsFileChooser;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

public final class AddAccountScreen extends GuiScreen {
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AccountRepository repository;
   private final List<AccountTypeButton> accountTypeButtons = new ArrayList<>();
   private GuiTextField primaryField;
   private GuiTextField secondaryField;
   private GuiTextField tokenField;
   private List<GuiTextField> textFields;
   private GuiButton createButton;
   private GuiButton cancelButton;
   private GuiButton browseButton;
   private GuiButton pasteButton;
   private GuiButton randomButton;
   private GuiButton copyLinkButton;
   private GuiButton openLinkButton;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private AccountType displayedAccountType;
   private boolean cookieFileValid;
   private String resolvedUuid = "";
   private String resolvedToken = "";

   public AddAccountScreen(AltManager altmanager, GuiScreen guiscreen, AccountRepository AccountRepository) {
      this.altManager = altmanager;
      this.previousScreen = guiscreen;
      this.repository = Objects.requireNonNull(AccountRepository, "adding account to null repository");
      this.taskLock = new AsyncTaskLock(altmanager, throwable -> this.statusRenderer.setStatus("Something went wrong. Check the log for details.", 5000));
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      this.addControlButtons();
      this.setTextFields();
      this.addAccountTypeButtons();
   }

   private void addControlButtons() {
      this.buttonList.clear();
      this.buttonList.add(this.createButton = new UiButton(0, 0, 0, 120, 20, "Add account").primary().icon(Ui.Icon.PLUS));
      this.buttonList.add(this.cancelButton = UiPage.backButton(1, this));
      this.buttonList.add(this.pasteButton = new UiButton(2, 0, 0, 56, 20, "Paste"));
      this.buttonList.add(this.browseButton = new UiButton(2, 0, 0, 56, 20, "Browse"));
      this.buttonList.add(this.randomButton = new UiButton(3, 0, 0, 56, 20, "Random"));
      this.buttonList.add(this.copyLinkButton = new UiButton(4, 0, 0, 56, 20, "Copy"));
      this.buttonList.add(this.openLinkButton = new UiButton(5, 0, 0, 56, 20, "Open").primary());
   }

   private void setTextFields() {
      if (this.primaryField == null) {
         this.primaryField = new GuiTextField(0, this.fontRendererObj, 0, 64, 200, 20);
      }

      if (this.secondaryField == null) {
         this.secondaryField = new GuiTextField(0, this.fontRendererObj, 0, this.primaryField.yPosition + 36, 200, 20);
      }

      if (this.tokenField == null) {
         this.tokenField = new GuiTextField(0, this.fontRendererObj, 0, this.secondaryField.yPosition + 36, 200, 20);
      }

      this.textFields = Arrays.asList(this.primaryField, this.secondaryField, this.tokenField);
      this.setButtonsAndVisibility();
   }

   protected void actionPerformed(GuiButton guibutton) throws IOException {
      if (guibutton == this.createButton) {
         this.submit();
      } else if (guibutton == this.cancelButton) {
         this.back();
      } else if (guibutton == this.browseButton) {
         this.browseCookieFiles();
      } else if (guibutton == this.randomButton) {
         this.secondaryField.setText(UUID.randomUUID().toString().replace("-", ""));
      } else if (guibutton == this.pasteButton) {
         this.paste();
      } else if (guibutton == this.copyLinkButton || guibutton == this.openLinkButton) {
         String link = this.retrieveBrowserLoginLink();
         if (link == null) {
            this.statusRenderer.setStatus("The sign-in link is not ready yet.", 2000);
         } else if (guibutton == this.openLinkButton) {
            if (!BrowserAccount.openUrl(link)) {
               AltManagerUtils.setClipboardText(link);
               this.statusRenderer.setStatus("Could not open a browser. The link was copied instead.", 4000);
            }
         } else {
            AltManagerUtils.setClipboardText(link);
            this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Sign-in link copied. Open it in any browser.", 3000);
         }
      }
   }

   private void submit() {
      if (this.taskLock.isLocked() || !this.createButton.enabled) {
         return;
      }

      if (this.getAccountType() == AccountType.COOKIE) {
         List<CookieAccount> list = this.parseCookieFile();
         if (list != null) {
            AtomicInteger finished = new AtomicInteger();
            this.statusRenderer.setStatus(EnumChatFormatting.YELLOW + "Signing in " + list.size() + " cookie account" + (list.size() == 1 ? "" : "s") + "...", 60000);
            for (CookieAccount account : list) {
               this.taskLock.execute(() -> {
                  LoginResult result = account.login();
                  this.mc.addScheduledTask(() -> this.login(account, result, finished.incrementAndGet() == list.size()));
               });
            }
         }
      } else {
         AbstractAccount account = Objects.requireNonNull(this.createAccountInstance());
         if (account instanceof SessionAccount) {
            this.login(account, account.login(), true);
         } else {
            this.statusRenderer.setStatus(EnumChatFormatting.YELLOW + "Signing in...", 60000);
            this.taskLock.execute(() -> {
               LoginResult result = account.login();
               this.mc.addScheduledTask(() -> this.login(account, result, true));
            });
         }
      }

      this.setButtonsAndVisibility();
   }

   private void paste() {
      String clipboard = AltManagerUtils.getClipboardText();
      if (clipboard == null || clipboard.trim().isEmpty()) {
         this.statusRenderer.setStatus("The clipboard is empty.", 2000);
         return;
      }
      String text = clipboard.trim();
      switch (this.getAccountType()) {
         case SESSION:
            String[] session = this.decodeSessionAccount(text);
            if (session != null) {
               this.primaryField.setText(session[0]);
               this.secondaryField.setText(session[1]);
               this.tokenField.setText(session[2]);
            } else if (looksLikeAccessToken(text)) {
               this.tokenField.setText(text);
               this.resolveProfileFromToken(text);
            } else {
               this.statusRenderer.setStatus("Paste name:uuid:token, a share code, or an access token.", 4000);
            }
            break;
         case CREDENTIALS:
            String[] credentials = AltManagerUtils.parseCredentialsLine(text);
            if (credentials != null) {
               this.primaryField.setText(credentials[0]);
               this.secondaryField.setText(credentials[1]);
            } else {
               this.statusRenderer.setStatus("Paste email:password or email|password.", 4000);
            }
            break;
         case BROWSER:
            this.secondaryField.setText(text);
            break;
         default:
            break;
      }
      this.setButtonsAndVisibility();
   }

   private void browseCookieFiles() {
      this.altManager.getThreadPool().execute(() -> {
         List<File> files = this.getCookieFiles();
         File initial = files.isEmpty() ? new File("") : files.get(0);
         WindowsFileChooser chooser = new WindowsFileChooser(initial.isDirectory() ? initial.getAbsolutePath() : initial.getParent());
         chooser.setMultiSelectionEnabled(true);
         chooser.setTitle("Select Cookie File(s)");
         chooser.setMaxNumberOfFiles(32);
         chooser.showOpenDialog(null);
         File[] selectedFiles = chooser.getSelectedFiles();
         if (selectedFiles.length != 0) {
            String paths = Arrays.stream(selectedFiles).map(File::getAbsolutePath).collect(Collectors.joining("|"));
            this.mc.addScheduledTask(() -> {
               this.primaryField.setText(paths);
               this.setCookieFileValid();
            });
         }
      });
   }

   private String[] decodeSessionAccount(String s) {
      try {
         String[] astring = s.split(":", 3);
         if (astring.length == 3 && AltManagerUtils.isUuid(astring[1])) {
            return astring;
         }

         astring = AltManagerUtils.decryptString(s).split(":", 3);
         return astring.length == 3 ? astring : null;
      } catch (Throwable throwable) {
         return null;
      }
   }

   private static boolean looksLikeAccessToken(String text) {
      return text.length() > 64 && text.split("\\.").length == 3 && !text.contains(" ");
   }

   /** Fills name and UUID from Minecraft Services for a bare access token pasted into the token field. */
   private void resolveProfileFromToken(String token) {
      if (this.resolvedToken.equals(token)) {
         return;
      }
      this.resolvedToken = token;
      this.statusRenderer.setStatus(EnumChatFormatting.YELLOW + "Looking up the profile for this token...", 10000);
      this.altManager.getThreadPool().execute(() -> {
         String name = null;
         String uuid = null;
         String failure = null;
         try {
            MinecraftServicesApi.Response response = MinecraftServicesApi.request("GET", "https://api.minecraftservices.com/minecraft/profile", token, null, null);
            if (response.status == 200) {
               JsonObject profile = new JsonParser().parse(response.body).getAsJsonObject();
               name = profile.get("name").getAsString();
               uuid = profile.get("id").getAsString();
            } else if (response.status == 401 || response.status == 403) {
               failure = "This access token is invalid or expired.";
            } else if (response.status == 404) {
               failure = "This token belongs to an account without a Minecraft profile.";
            } else {
               failure = "Profile lookup failed with HTTP " + response.status + ".";
            }
         } catch (IOException | RuntimeException exception) {
            failure = "Could not reach Minecraft Services.";
         }
         String resolvedName = name;
         String resolvedId = uuid;
         String message = failure;
         this.mc.addScheduledTask(() -> {
            if (this.getAccountType() != AccountType.SESSION || !this.tokenField.getText().equals(token)) {
               return;
            }
            if (message != null) {
               this.statusRenderer.setStatus(message, 5000);
            } else {
               this.primaryField.setText(resolvedName);
               this.secondaryField.setText(resolvedId);
               this.resolvedUuid = resolvedName;
               this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Token belongs to " + resolvedName + ".", 4000);
            }
            this.setButtonsAndVisibility();
         });
      });
   }

   private void login(AbstractAccount account, LoginResult result, boolean last) {
      if (result.isSuccessfulLogin()) {
         if (account.getRepository() == null) {
            this.repository.addAccount(account);
         }
         this.altManager.getStorageManager().setAutoSaveRequired();
         this.altManager.getMainScreen().setStatus(EnumChatFormatting.GREEN + "Added " + account.getUsername() + " to " + this.repository.getName() + ".");
         if (last) {
            this.back();
         }
      } else {
         if (result.getResponseType() == LoginResponseType.NO_MINECRAFT_PROFILE) {
            this.mc.displayGuiScreen(new CreateProfileScreen(this.previousScreen, this.altManager, account, this.repository));
            return;
         }

         this.statusRenderer.setStatus(result.getResponseType().getDescription(), 6000);
      }
   }

   private AbstractAccount createAccountInstance() {
      switch (this.getAccountType()) {
         case SESSION:
            return new SessionAccount(this.primaryField.getText().trim(), AltManagerUtils.parseUuid(this.secondaryField.getText().trim()), this.tokenField.getText().trim());
         case CREDENTIALS:
            return new CredentialsAccount(this.primaryField.getText().trim(), this.secondaryField.getText());
         case BROWSER:
            return new BrowserAccount(this.secondaryField.getText().trim());
         default:
            throw new IllegalStateException();
      }
   }

   private List<CookieAccount> parseCookieFile() {
      ArrayList<CookieAccount> arraylist = new ArrayList<>();
      List<File> list = this.getCookieFiles();

      for (File file1 : list) {
         byte[] abyte;
         try {
            abyte = Files.readAllBytes(file1.toPath());
         } catch (IOException ioexception) {
            continue;
         }

         if (abyte.length >= 32) {
            if (ByteBuffer.wrap(abyte, 0, 4).order(ByteOrder.BIG_ENDIAN).getInt() == 1347093252) {
               try {
                  ZipInputStream zipinputstream;
                  ZipEntry zipentry;
                  for (zipinputstream = new ZipInputStream(new ByteArrayInputStream(abyte));
                     (zipentry = zipinputstream.getNextEntry()) != null;
                     zipinputstream.closeEntry()
                  ) {
                     if (!zipentry.isDirectory()) {
                        byte[] abyte1 = IOUtils.readAllBytes(zipinputstream);
                        arraylist.add(new CookieAccount(abyte1));
                     }
                  }

                  zipinputstream.close();
               } catch (Throwable throwable) {
                  this.altManager.getLogger().warn("Failed to process ZIP file {}", new Object[]{file1, throwable});
               }
            } else {
               arraylist.add(new CookieAccount(abyte));
            }
         }
      }

      arraylist.removeIf(CookieAccount::isEmpty);
      if (arraylist.isEmpty()) {
         this.statusRenderer.setStatus("No Microsoft sign-in cookies were found in the selected file" + (list.size() > 1 ? "s" : "") + ".", 5000);
         return null;
      } else {
         return arraylist;
      }
   }

   public void onGuiClosed() {
      super.onGuiClosed();
      BrowserAccount.stopOAuthServer();
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_TAB) {
         this.focusNextField();
         return;
      }
      boolean primaryChanged = this.primaryField.textboxKeyTyped(typedChar, keyCode);
      boolean secondaryChanged = !primaryChanged && this.secondaryField.textboxKeyTyped(typedChar, keyCode);
      boolean tokenChanged = !primaryChanged && !secondaryChanged && this.tokenField.textboxKeyTyped(typedChar, keyCode);
      if (!primaryChanged && !secondaryChanged && !tokenChanged) {
         if (keyCode == Keyboard.KEY_ESCAPE && this.cancelButton.enabled) {
            this.back();
            return;
         }
         if (keyCode == Keyboard.KEY_RETURN) {
            this.setButtonsAndVisibility();
            this.submit();
            return;
         }
      } else {
         if (primaryChanged && this.getAccountType() == AccountType.COOKIE) {
            this.setCookieFileValid();
         }

         if (primaryChanged && this.getAccountType() == AccountType.SESSION) {
            this.setPlayerUuid();
         }

         if (tokenChanged && this.getAccountType() == AccountType.SESSION && this.primaryField.getText().isEmpty()
            && looksLikeAccessToken(this.tokenField.getText().trim())) {
            this.resolveProfileFromToken(this.tokenField.getText().trim());
         }
      }

      this.setButtonsAndVisibility();
   }

   private void focusNextField() {
      List<GuiTextField> focusable = new ArrayList<>();
      for (GuiTextField field : this.textFields) {
         if (field.getVisible() && field != this.primaryField || field == this.primaryField && this.getAccountType() != AccountType.BROWSER) {
            focusable.add(field);
         }
      }
      if (focusable.isEmpty()) {
         return;
      }
      int current = -1;
      for (int i = 0; i < focusable.size(); i++) {
         if (focusable.get(i).isFocused()) {
            current = i;
         }
      }
      int next = (current + 1) % focusable.size();
      for (int i = 0; i < focusable.size(); i++) {
         focusable.get(i).setFocused(i == next);
      }
   }

   private void setPlayerUuid() {
      String s = this.primaryField.getText().trim();
      if (AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(s).matches()) {
         if (!this.resolvedUuid.equals(s)) {
            this.resolvedUuid = s;
            this.altManager.getThreadPool().execute(() -> {
               String uuid;
               try {
                  uuid = MinecraftServicesApi.getUuidForUsername(s);
               } catch (IOException exception) {
                  uuid = "";
               }

               final String resolved = uuid;
               this.mc.addScheduledTask(() -> {
                  if (this.getAccountType() == AccountType.SESSION && this.primaryField.getText().trim().equals(s)) {
                     this.secondaryField.setText(resolved);
                     this.setButtonsAndVisibility();
                  }
               });
            });
         }
      }
   }

   private void back() {
      this.mc.displayGuiScreen(this.previousScreen);
   }

   private void addAccountTypeButtons() {
      this.accountTypeButtons.clear();
      for (AccountType accountType : AccountType.values()) {
         this.accountTypeButtons.add(new AccountTypeButton(this, 0, 0, accountType));
      }
      this.layoutForm();
   }

   private static final int FORM_WIDTH = 460;
   private static final int FIELD_PITCH = 40;
   private int cardTop;
   private int cardBottom;

   /** Lays the form out as one card: method switcher, hint, labelled fields with inline helpers, then the submit button. */
   private void layoutForm() {
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      this.cardTop = UiPage.CONTENT_TOP;
      int inner = right - left - 28;
      int segmentWidth = inner / Math.max(1, this.accountTypeButtons.size());
      for (int i = 0; i < this.accountTypeButtons.size(); i++) {
         this.accountTypeButtons.get(i).setBounds(left + 14 + i * segmentWidth + 2, this.cardTop + 16, segmentWidth - 4, 20);
      }
      AccountType type = this.getAccountType();
      int y = this.cardTop + 92;
      int fieldLeft = left + 14;
      for (GuiTextField field : this.textFields) {
         field.xPosition = fieldLeft;
         field.width = inner;
         field.height = 20;
      }
      // Primary row.
      this.primaryField.yPosition = y;
      if (type == AccountType.COOKIE) {
         this.primaryField.width = inner - 62;
         placeButton(this.browseButton, right - 14 - 56, y);
      } else if (type == AccountType.BROWSER) {
         this.primaryField.width = inner - 124;
         placeButton(this.copyLinkButton, right - 14 - 118, y);
         placeButton(this.openLinkButton, right - 14 - 56, y);
      } else {
         this.primaryField.width = inner - 62;
         placeButton(this.pasteButton, right - 14 - 56, y);
      }
      y += FIELD_PITCH;
      if (type != AccountType.COOKIE) {
         this.secondaryField.yPosition = y;
         if (type == AccountType.SESSION) {
            this.secondaryField.width = inner - 62;
            placeButton(this.randomButton, right - 14 - 56, y);
         } else if (type == AccountType.BROWSER) {
            this.secondaryField.width = inner - 62;
            placeButton(this.pasteButton, right - 14 - 56, y);
         }
         y += FIELD_PITCH;
      }
      if (type == AccountType.SESSION) {
         this.tokenField.yPosition = y;
         y += FIELD_PITCH;
      }
      this.createButton.xPosition = right - 14 - this.createButton.width;
      this.createButton.yPosition = y + 2;
      this.cardBottom = y + 36;
   }

   private static void placeButton(GuiButton button, int x, int y) {
      button.xPosition = x;
      button.yPosition = y;
      button.width = 56;
      button.height = 20;
   }

   private String getPrimaryLabel() {
      switch (this.getAccountType()) {
         case COOKIE:
            return "Cookie files  \u00b7  Netscape text, ZIP or folder";
         case BROWSER:
            return "Microsoft sign-in link";
         case CREDENTIALS:
            return "Email";
         default:
            return "Username";
      }
   }

   private String getSecondaryLabel() {
      switch (this.getAccountType()) {
         case BROWSER:
            return "Refresh token  \u00b7  filled in after you sign in";
         case SESSION:
            String uuid = this.secondaryField.getText().trim();
            return (uuid.isEmpty() || AltManagerUtils.isUuid(uuid) ? "" : EnumChatFormatting.RED) + "UUID";
         default:
            return "Password";
      }
   }

   private String getHint() {
      switch (this.getAccountType()) {
         case COOKIE:
            return "Signs in with exported live.com browser cookies. Several files add several accounts.";
         case BROWSER:
            return "Open the link, sign in with Microsoft, and the account is added automatically.";
         case CREDENTIALS:
            return "Signs in with email and password. Accounts with 2FA need the Browser type.";
         default:
            return "Reuses an existing session. Paste name:uuid:token, a share code or an access token.";
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiPage.chrome(this, this.repository.getName(), "Add account");
      int left = UiPage.left(this, FORM_WIDTH);
      int right = left + UiPage.width(this, FORM_WIDTH);
      Ui.panel(left, this.cardTop, right, this.cardBottom);
      Ui.rounded(left + 14, this.cardTop + 14, right - 14, this.cardTop + 38, 6, Ui.INSET);
      for (AccountTypeButton button : this.accountTypeButtons) {
         button.draw(mouseX, mouseY);
      }
      java.util.List<String> hint = Ui.font().listFormattedStringToWidth(this.getHint(), right - left - 28);
      float hintY = this.cardTop + 46;
      for (String line : hint.subList(0, Math.min(2, hint.size()))) {
         Ui.text(line, left + 14, hintY, Ui.DIM);
         hintY += 10;
      }
      Ui.separator(left + 14, right - 14, this.cardTop + 70);

      UiPage.label(this.getPrimaryLabel(), left + 14, this.primaryField.yPosition - 12);
      Ui.field(this.primaryField, null);
      if (this.secondaryField.getVisible()) {
         UiPage.label(this.getSecondaryLabel(), left + 14, this.secondaryField.yPosition - 12);
         boolean secret = this.getAccountType() == AccountType.CREDENTIALS || this.getAccountType() == AccountType.BROWSER;
         Ui.field(this.secondaryField, null, secret);
      }
      if (this.tokenField.getVisible()) {
         UiPage.label("Access token", left + 14, this.tokenField.yPosition - 12);
         Ui.field(this.tokenField, null, true);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
      this.statusRenderer.drawFooter(this.width / 2, this.cardBottom + 14, right - left);
   }

   public void updateScreen() {
      this.primaryField.updateCursorCounter();
      this.secondaryField.updateCursorCounter();
      this.tokenField.updateCursorCounter();
      if (this.getAccountType() == AccountType.BROWSER) {
         String link = this.retrieveBrowserLoginLink();
         this.primaryField.setText(link == null ? "Starting the sign-in listener..." : link);
      }

      this.setButtonsAndVisibility();
   }

   private String retrieveBrowserLoginLink() {
      return BrowserAccount.startOAuthServerAndGetLoginUrl(this::addBrowserAccount);
   }

   private void addBrowserAccount(String refreshToken) {
      this.mc.addScheduledTask(() -> {
         this.statusRenderer.setStatus(EnumChatFormatting.GREEN + "Microsoft sign-in received, finishing up...", 60000);
         this.secondaryField.setText(refreshToken);
      });
      this.taskLock.execute(() -> {
         BrowserAccount account = new BrowserAccount(refreshToken);
         LoginResult result = account.login();
         this.mc.addScheduledTask(() -> this.login(account, result, true));
      });
   }

   private void setButtonsAndVisibility() {
      AccountType accountType = this.getAccountType();
      this.primaryField.setMaxStringLength(accountType == AccountType.COOKIE ? 1024 : 128);
      this.tokenField.setMaxStringLength(4096);
      this.secondaryField.setMaxStringLength(4096);
      if (this.displayedAccountType != accountType) {
         this.displayedAccountType = accountType;

         for (GuiTextField guitextfield : this.textFields) {
            guitextfield.setFocused(false);
            guitextfield.setText("");
         }

         if (accountType == AccountType.COOKIE) {
            this.primaryField.setText(this.altManager.getStorageManager().getLastCookieFilePath());
            this.setCookieFileValid();
         }

         this.resolvedToken = "";
         this.resolvedUuid = "";
         this.primaryField.setFocused(accountType != AccountType.BROWSER);
         this.secondaryField.setFocused(accountType == AccountType.BROWSER);
      }

      this.pasteButton.visible = accountType != AccountType.COOKIE;
      this.pasteButton.yPosition = accountType == AccountType.BROWSER ? this.secondaryField.yPosition : this.primaryField.yPosition;
      this.browseButton.visible = accountType == AccountType.COOKIE;
      this.randomButton.visible = accountType == AccountType.SESSION;
      this.tokenField.setVisible(accountType == AccountType.SESSION);
      this.secondaryField.setVisible(accountType != AccountType.COOKIE);
      boolean editablePrimary = accountType != AccountType.BROWSER;
      this.primaryField.setEnabled(editablePrimary);
      if (!editablePrimary && this.primaryField.isFocused()) {
         this.primaryField.setFocused(false);
      }

      this.copyLinkButton.visible = this.openLinkButton.visible = accountType == AccountType.BROWSER;
      boolean valid = true;
      if (accountType == AccountType.SESSION) {
         valid = AltManagerUtils.isUuid(this.secondaryField.getText().trim())
            && AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(this.primaryField.getText().trim()).matches()
            && !this.tokenField.getText().trim().isEmpty();
      } else if (accountType == AccountType.CREDENTIALS) {
         valid = !this.secondaryField.getText().isEmpty() && !this.primaryField.getText().trim().isEmpty();
      } else if (accountType == AccountType.COOKIE) {
         valid = this.cookieFileValid;
      } else if (accountType == AccountType.BROWSER) {
         valid = !this.secondaryField.getText().trim().isEmpty();
      }

      boolean busy = this.taskLock.isLocked();
      this.createButton.enabled = !busy && valid;
      this.createButton.displayString = busy ? "Signing in..." : "Add account";
      this.cancelButton.enabled = !busy;
      if (!this.accountTypeButtons.isEmpty()) {
         this.layoutForm();
      }
   }

   boolean isBusy() {
      return this.taskLock.isLocked();
   }

   AltManager getAltManager() {
      return altManager;
   }

   net.minecraft.client.gui.FontRenderer getFontRenderer() {
      return fontRendererObj;
   }

   void refreshAccountTypeControls() {
      setButtonsAndVisibility();
   }

   /** Paths separated by '|'. A directory contributes every regular file directly inside it. */
   private List<File> getCookieFiles() {
      ArrayList<File> files = new ArrayList<>();
      for (String path : this.primaryField.getText().split("\\|")) {
         String trimmed = path.trim();
         if (trimmed.length() < 2) {
            continue;
         }
         File file = new File(trimmed);
         if (file.isDirectory()) {
            File[] children = file.listFiles(File::isFile);
            if (children != null) {
               Arrays.sort(children);
               files.addAll(Arrays.asList(children));
            }
         } else {
            files.add(file);
         }
      }
      return files;
   }

   public void setCookieFileValid() {
      this.cookieFileValid = this.getCookieFiles().stream().anyMatch(File::isFile);
      if (this.cookieFileValid) {
         this.altManager.getStorageManager().setLastCookieFilePath(this.primaryField.getText());
      }
   }

   private boolean isCollidingWithTextFields(int y) {
      for (GuiTextField guitextfield : this.textFields) {
         if (guitextfield.getVisible() && y <= guitextfield.yPosition + guitextfield.height + 9) {
            return true;
         }
      }
      if (this.getAccountType() == AccountType.BROWSER && y <= this.openLinkButton.yPosition + 24) {
         return true;
      }

      return false;
   }

   private AccountType getAccountType() {
      return this.altManager.getStorageManager().getSelectedAddAccountType();
   }

   protected void mouseClicked(int i, int j, int k) throws IOException {
      this.primaryField.mouseClicked(i, j, k);
      this.secondaryField.mouseClicked(i, j, k);
      this.tokenField.mouseClicked(i, j, k);

      for (AccountTypeButton AccountTypeButton : this.accountTypeButtons) {
         AccountTypeButton.mouseClicked(i, j, k);
      }

      super.mouseClicked(i, j, k);
   }
}
