package dev.pugrilla.altmanager.account;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.client.MinecraftReflection;
import dev.pugrilla.altmanager.client.SessionController;
import dev.pugrilla.altmanager.auth.SessionRefreshPolicy;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.gui.AccountDoubleClickAction;
import dev.pugrilla.altmanager.gui.AltManagerScreen;
import dev.pugrilla.altmanager.gui.PlayerHeadRenderer;
import dev.pugrilla.altmanager.network.BanCheckNetworkManager;
import dev.pugrilla.altmanager.network.HypixelBanHandler;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiListExtended.IGuiListEntry;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerLoginClient;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.login.client.C00PacketLoginStart;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.Session;

public abstract class AbstractAccount implements IGuiListEntry {
   protected static final String UNINITIALIZED_USERNAME = "UninitAcc";
   protected static final UUID NIL_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
   private static final int HEAD_SIZE = 32;
   private static final int TEXT_LEFT = HEAD_SIZE + 5;
   private final AccountType accountType;
   private final Object loginLock = new Object();
   private volatile String username;
   private volatile UUID uuid;
   private volatile String accessToken;
   private long lastUsed;
   private long creationTime;
   private volatile long lastRefresh;
   private volatile AccountRepository repository;
   private PlayerHeadRenderer playerHead;
   private long lastRenderTime;
   private int consecutiveRenders;
   private long lastClickTime;
   private volatile boolean doubleClickActionRunning;
   private byte[] pendingEncryptedData;
   private boolean pendingDataContainsAccessToken;

   protected AbstractAccount(AccountType AccountType, String s, UUID uuid, String s1) {
      this.accountType = AccountType;
      this.username = s;
      this.uuid = uuid;
      this.accessToken = s1;
   }

   public final long getCreationTime() {
      return this.creationTime;
   }

   public final void setCreationTime(long i) {
      this.creationTime = i;
   }

   public final void setLastRefresh(long i) {
      this.lastRefresh = i;
   }

   public final long getLastRefresh() {
      return this.lastRefresh;
   }

   /** Expiry of the cached access token in epoch milliseconds, or -1 when unknown. */
   public final long getSessionExpiry() {
      return SessionRefreshPolicy.getExpiry(this.accessToken);
   }

   public final boolean isRefreshable() {
      return this.accountType != AccountType.SESSION;
   }

   public final boolean shouldRefreshSessionAutomatically() {
      return this.repository != null && this.repository.getEncryption().isDecrypted()
         && this.repository.getAltManager().getStorageManager().isAutoRefreshSession()
         && this.isRefreshable()
         && SessionRefreshPolicy.needsRefresh(this.accessToken, this.lastRefresh, System.currentTimeMillis());
   }

   public final LoginResult login() {
      synchronized (this.loginLock) {
         LoginResult result = this.loginImpl();
         Session session = result.getSession();
         synchronized (this) {
            if (session != null && result.getResponseType() == LoginResponseType.SUCCESS) {
               this.username = session.getUsername();
               this.setUuid(session.getProfile().getId());
               this.accessToken = session.getToken();
               this.setLastRefresh(System.currentTimeMillis());
            } else if (session != null && result.getResponseType() == LoginResponseType.NO_MINECRAFT_PROFILE) {
               this.accessToken = session.getToken();
            }
         }
         AccountRepository owner = this.repository;
         if (owner != null && owner.getAltManager() != null) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
               owner.invalidateViewingAccountList();
               owner.getAltManager().getStorageManager().setAutoSaveRequired();
            });
         }
         return result;
      }
   }

   public final void setMinecraftSessionAndRefreshIfNeeded() {
      if (this.repository != null) {
         this.repository.getAltManager().getSessionController().useAccount(this, true, false);
      }
   }

   public final LoginResult prepareSession(boolean autoRefresh, boolean forceRefresh) {
      synchronized (this.loginLock) {
         boolean refreshable = this.isRefreshable();
         if (autoRefresh && refreshable && (forceRefresh
            || SessionRefreshPolicy.needsRefresh(this.accessToken, this.lastRefresh, System.currentTimeMillis()))) {
            return this.login();
         }
         LoginResult validation = this.validateSession();
         if (autoRefresh && refreshable && validation.getResponseType() == LoginResponseType.INVALID_ACCOUNT) {
            return this.login();
         }
         return validation;
      }
   }

   protected LoginResult validateSession() {
      if (this.accessToken == null || this.accessToken.isEmpty()) {
         return new LoginResult(LoginResponseType.INVALID_ACCOUNT);
      }
      return MinecraftServicesApi.validateSession(this.createSessionObject());
   }

   public final void setMinecraftSession(boolean flag) {
      Minecraft minecraft = Minecraft.getMinecraft();
      if (!minecraft.isCallingFromMinecraftThread()) {
         minecraft.addScheduledTask(() -> this.setMinecraftSession(flag));
         return;
      }
      if (this.repository == null || !this.repository.getEncryption().isDecrypted()) {
         return;
      }
      MinecraftReflection.setMinecraftSession(minecraft, this.createSessionObject());
      if (flag) {
         this.setLastUsed(System.currentTimeMillis());
         this.repository.getAltManager().getStorageManager().setAutoSaveRequired();
         try {
            this.repository.getAltManager().getStorageManager().save();
         } catch (IOException failure) {
            this.repository.getAltManager().getLogger().warn("Could not persist the last-used account", failure);
         }
      }

      this.repository
         .getAltManager()
         .getLogger()
         .info("Logged into account {} ({})", new Object[]{this.username, this.getAccountType().getName().toLowerCase()});
   }

   public final Session createSessionObject() {
      return new Session(this.getUsername(), this.getUuid().toString(), this.getAccessToken(), "mojang");
   }

   protected abstract LoginResult loginImpl();

   protected abstract void deserialize(DataInputStream datainputstream) throws IOException;

   protected abstract void serialize(DataOutputStream dataoutputstream) throws IOException;

   public final void setRepository(AccountRepository AccountRepository) {
      this.repository = AccountRepository;
   }

   public final AccountRepository getRepository() {
      return this.repository;
   }

   public final AccountType getAccountType() {
      return this.accountType;
   }

   public final String getUsername() {
      return this.username;
   }

   public final void setUsername(String s) {
      this.username = s;
      if (this.repository != null) {
         this.repository.invalidateViewingAccountList();
      }
   }

   public final UUID getUuid() {
      return this.uuid;
   }

   public final void setUuid(UUID uuid) {
      if (!uuid.equals(this.uuid)) {
         this.playerHead = null;
      }
      this.uuid = uuid;
   }

   public final void setLastUsed(long i) {
      this.lastUsed = i;
      if (this.repository != null) {
         this.repository.invalidateViewingAccountList();
      }
   }

   public final long getLastUsed() {
      return this.lastUsed;
   }

   public final String getAccessToken() {
      return this.accessToken;
   }

   public final boolean isInDoubleClick() {
      return this.doubleClickActionRunning || (this.repository != null
         && this.repository.getAltManager().getSessionController().isSwitching(this));
   }

   public void setSelected(int i, int j, int k) {
   }

   public void drawEntry(int index, int x, int y, int width, int height, int mouseX, int mouseY, boolean hovered) {
      Minecraft minecraft = Minecraft.getMinecraft();
      FontRenderer font = minecraft.fontRendererObj;
      AltManager manager = this.repository.getAltManager();
      AltManagerScreen screen = manager.getMainScreen();
      SessionController sessions = manager.getSessionController();
      List<AbstractAccount> multiSelection = screen.getMultiSelectionAccounts();
      boolean checked = multiSelection.contains(this);
      boolean highlighted = this.repository.getSelectedAccount() == this && multiSelection.isEmpty();
      boolean selected = checked || highlighted;
      boolean active = sessions.isActive(this);
      boolean busy = this.isInDoubleClick();
      SessionController.Status sessionStatus = sessions.getStatus(this);
      long now = System.currentTimeMillis();

      GlStateManager.enableBlend();
      int panel = selected ? ColorUtils.rgba(70, 72, 78, 205) : hovered ? ColorUtils.rgba(52, 54, 60, 190) : ColorUtils.rgba(38, 40, 44, 160);
      int left = x - 1;
      int right = x + width - 3;
      Gui.drawRect(left, y - 1, right, y + height + 1, panel);
      if (selected) {
         Gui.drawRect(left, y - 1, right, y, ColorUtils.rgba(255, 255, 255, 40));
         Gui.drawRect(left, y + height, right, y + height + 1, ColorUtils.rgba(0, 0, 0, 90));
      }
      if (active) {
         Gui.drawRect(left, y - 1, left + 2, y + height + 1, ColorUtils.ACCENT);
      } else if (checked) {
         Gui.drawRect(left, y - 1, left + 2, y + height + 1, 0xFF6FB7FF);
      }

      int brightness = busy ? 150 : selected ? 255 : hovered ? 235 : 205;
      int textX = x + TEXT_LEFT;

      // Right column: type badge, optional ACTIVE badge, ban state.
      int badgeRight = right - 4;
      String typeLabel = this.accountType.getName().toUpperCase();
      int typeBadgeWidth = this.drawBadge(screen, font, typeLabel, badgeRight, y + 2, ColorUtils.rgba(0, 0, 0, 90), ColorUtils.grayscaleWithAlpha(brightness - 40, 255));
      badgeRight -= typeBadgeWidth + 3;
      if (active) {
         badgeRight -= this.drawBadge(screen, font, "ACTIVE", badgeRight, y + 2, 0xDC183D27, ColorUtils.SUCCESS) + 3;
      }
      long banExpiry = this.getBanExpiry();
      if (banExpiry != HypixelBanHandler.UNKNOWN) {
         String banText;
         int banColor;
         if (banExpiry == HypixelBanHandler.PERMANENT_BAN) {
            banText = "Permanently banned";
            banColor = ColorUtils.ERROR;
         } else if (banExpiry > 0L && now < banExpiry) {
            banText = "Banned " + AltManagerUtils.formatDurationShort(banExpiry - now);
            banColor = ColorUtils.ERROR;
         } else {
            banText = "Unbanned";
            banColor = ColorUtils.SUCCESS;
         }
         screen.drawSmallStringWithShadow(banText, right - 4 - font.getStringWidth(banText) / 2.0F, y + height - 6, ColorUtils.withAlpha(banColor, brightness));
      }

      // Left column: name, status / last use, creation.
      int nameWidth = Math.max(0, badgeRight - textX - 4);
      font.drawStringWithShadow(font.trimStringToWidth(this.username, nameWidth), textX, y + 3, ColorUtils.grayscale(brightness));
      String secondary;
      int secondaryColor;
      if (sessionStatus != null) {
         secondary = sessionStatus.getMessage();
         secondaryColor = sessionStatus.isError() ? ColorUtils.ERROR : sessionStatus.isPending() ? ColorUtils.WARNING : ColorUtils.SUCCESS;
         if (hovered && sessionStatus.isError()) {
            screen.setRowStatusTooltip(secondary);
         }
      } else {
         secondary = this.getLastUsed() == 0L ? "Never used" : "Used " + AltManagerUtils.formatRelativeTime(this.getLastUsed(), " ago");
         secondaryColor = ColorUtils.grayscale(brightness - 60);
      }
      int secondaryWidth = Math.max(0, right - 4 - textX);
      font.drawStringWithShadow(font.trimStringToWidth(secondary, secondaryWidth), textX, y + 14, secondaryColor);
      String creation = "Added " + this.getCreationTimeText();
      screen.drawSmallStringWithShadow(creation, textX, y + height - 6, ColorUtils.grayscale(brightness - 90));

      long sinceLastRender = now - this.lastRenderTime;
      if (sinceLastRender >= 50L) {
         this.lastRenderTime = now;
         if (sinceLastRender >= 500L) {
            this.consecutiveRenders = 0;
         } else {
            this.consecutiveRenders++;
         }
      }

      if (this.consecutiveRenders >= 2) {
         this.getAndInitPlayerHead();
      }

      if (this.playerHead != null) {
         this.playerHead.ensureSkinDownloaded();
         this.playerHead.drawHead(x, y, HEAD_SIZE);
      } else {
         PlayerHeadRenderer.drawFace(null, this.uuid, x, y, HEAD_SIZE);
      }
   }

   /** Draws a small right-aligned pill and returns its width. */
   private int drawBadge(AltManagerScreen screen, FontRenderer font, String text, int rightEdge, int y, int background, int color) {
      int textWidth = font.getStringWidth(text) / 2;
      int badgeWidth = textWidth + 6;
      Gui.drawRect(rightEdge - badgeWidth, y, rightEdge, y + 8, background);
      screen.drawSmallStringWithShadow(text, rightEdge - badgeWidth + 3, y + 2, color);
      return badgeWidth;
   }

   private String getCreationTimeText() {
      long i = this.getCreationTime();
      return AltManagerUtils.formatTimestamp(i) + " (" + AltManagerUtils.formatRelativeTime(i, " ago") + ")";
   }

   public PlayerHeadRenderer getAndInitPlayerHead() {
      if (this.playerHead == null) {
         this.playerHead = new PlayerHeadRenderer(this.getUsername(), this.getUuid(), this.repository.getAltManager());
      }

      return this.playerHead;
   }

   public boolean mousePressed(int index, int mouseX, int mouseY, int button, int relativeX, int relativeY) {
      AltManagerScreen screen = this.repository.getAltManager().getMainScreen();
      List<AbstractAccount> multiSelection = screen.getMultiSelectionAccounts();
      boolean shift = GuiScreen.isShiftKeyDown();
      boolean ctrl = GuiScreen.isCtrlKeyDown();
      if (shift || ctrl) {
         List<AbstractAccount> view = this.repository.getViewingAccountList();
         AbstractAccount anchor = screen.getSelectionAnchor();
         if (anchor == null || !view.contains(anchor)) {
            anchor = this.repository.getSelectedAccount();
         }
         if (shift && anchor != null && view.contains(anchor)) {
            int from = view.indexOf(anchor);
            int to = view.indexOf(this);
            if (!ctrl) {
               multiSelection.clear();
            }
            for (int i = Math.min(from, to); i <= Math.max(from, to); i++) {
               screen.addToMultiSelection(view.get(i));
            }
         } else {
            if (multiSelection.isEmpty() && anchor != null && anchor != this && view.contains(anchor)) {
               multiSelection.add(anchor);
            }
            if (multiSelection.contains(this)) {
               multiSelection.remove(this);
            } else {
               multiSelection.add(this);
            }
            screen.setSelectionAnchor(this);
         }
         this.lastClickTime = 0L;
         return true;
      }

      multiSelection.clear();
      this.repository.setSelectedAccount(this);
      screen.setSelectionAnchor(this);
      if (!this.isInDoubleClick() && System.currentTimeMillis() - this.lastClickTime < 350L) {
         this.lastClickTime = 0L;
         this.runDoubleClickAction();
      } else {
         this.lastClickTime = System.currentTimeMillis();
      }
      return true;
   }

   private void runDoubleClickAction() {
      AccountDoubleClickAction action = this.repository.getAltManager().getStorageManager().getAccountDoubleClickAction();
      if (!action.isAsync()) {
         action.getAction().accept(this);
         return;
      }
      this.doubleClickActionRunning = true;
      AccountRepository owner = this.repository;
      try {
         owner.getAltManager().getThreadPool().execute(() -> {
            try {
               action.getAction().accept(this);
            } catch (Throwable failure) {
               owner.getAltManager().getLogger().warn("Account action failed ({})", failure.getClass().getSimpleName());
               Minecraft.getMinecraft().addScheduledTask(() -> owner.getAltManager().getMainScreen().setStatus("Account action failed. Please try again."));
            } finally {
               this.doubleClickActionRunning = false;
            }
         });
      } catch (RuntimeException failure) {
         this.doubleClickActionRunning = false;
         owner.getAltManager().getMainScreen().setStatus("Could not start account action. Please try again.");
      }
   }

   public void mouseReleased(int i, int j, int k, int l, int i1, int j1) {
   }

   @Override
   public String toString() {
      return "AbstractAccount{accountType="
         + this.accountType
         + ", username='"
         + this.username
         + '\''
         + ", uuid="
         + this.uuid
         + ", repository="
         + (this.repository == null ? null : this.repository.getName())
         + '}';
   }

   public final boolean hasPendingEncryptedData() {
      return this.pendingEncryptedData != null;
   }

   /** Captures the encrypted form of this account so the repository can forget its key. */
   final synchronized void prepareForLock() throws IOException {
      if (this.pendingEncryptedData == null) {
         this.pendingEncryptedData = this.serializeDataToBytes(true);
         this.pendingDataContainsAccessToken = true;
      }
   }

   public final void decryptIfWaitingPassword() throws IOException {
      byte[] abyte = this.pendingEncryptedData;
      if (abyte != null) {
         boolean containsAccessToken = this.pendingDataContainsAccessToken;
         this.pendingEncryptedData = null;
         this.pendingDataContainsAccessToken = false;

         try {
            this.deserializeDataFromBytes(abyte, containsAccessToken);
         } catch (IOException | RuntimeException exception) {
            this.pendingEncryptedData = abyte;
            this.pendingDataContainsAccessToken = containsAccessToken;
            throw exception;
         }
      }
   }

   public final void deserializeDataFromBytes(byte[] abyte) throws IOException {
      this.deserializeDataFromBytes(abyte, false);
   }

   public final void deserializeDataFromBytes(byte[] abyte, boolean containsAccessToken) throws IOException {
      if (this.pendingEncryptedData != null) {
         throw new RuntimeException("Attempted to deserialize while waiting for decryption");
      }

      if (!this.repository.getEncryption().isDecrypted()) {
         this.pendingEncryptedData = abyte;
         this.pendingDataContainsAccessToken = containsAccessToken;
      } else {
         DataInputStream input = new DataInputStream(new ByteArrayInputStream(this.repository.getEncryption().decryptRaw(abyte)));
         if (containsAccessToken) {
            this.accessToken = input.readUTF();
         }

         this.deserialize(input);
      }
   }

   public final byte[] serializeDataToBytes() throws IOException {
      return this.serializeDataToBytes(false);
   }

   public final synchronized byte[] serializeDataToBytes(boolean includeAccessToken) throws IOException {
      if (!this.repository.getEncryption().isDecrypted()) {
         byte[] abyte1 = this.pendingEncryptedData;
         if (abyte1 == null) {
            throw new RuntimeException("Tried to serialize encrypted account but never received encrypted data");
         } else if (this.pendingDataContainsAccessToken != includeAccessToken) {
            throw new IOException("Unlock this legacy encrypted repository before saving it in the current format");
         } else {
            return abyte1;
         }
      } else {
         ByteArrayOutputStream bytearrayoutputstream = new ByteArrayOutputStream();
         DataOutputStream output = new DataOutputStream(bytearrayoutputstream);
         if (includeAccessToken) {
            output.writeUTF(this.accessToken == null ? "" : this.accessToken);
         }

         this.serialize(output);
         byte[] abyte = bytearrayoutputstream.toByteArray();
         return this.repository.getEncryption().encryptRaw(abyte);
      }
   }

   public void resetSkin() {
      if (this.playerHead != null) {
         this.playerHead.resetSkin();
      }
   }

   public long getBanExpiry() {
      return this.repository.getAltManager().getStorageManager().getBanExpiry(this.getUuid());
   }

   public void setBanExpiry(long i) {
      this.repository.getAltManager().getStorageManager().setBanExpiry(this.getUuid(), i);
   }

   public void startBanCheck() {
      AccountRepository owner = this.repository;
      if (owner == null || !owner.getEncryption().isDecrypted()) {
         return;
      }
      AltManager altmanager = owner.getAltManager();
      LoginResult prepared = this.prepareSession(altmanager.getStorageManager().isAutoRefreshSession(), false);
      if (!prepared.isSuccessfulLogin()) {
         Minecraft.getMinecraft().addScheduledTask(() -> altmanager.getMainScreen().setStatus(prepared.getResponseType().getDescription()));
         return;
      }

      InetAddress inetaddress;
      try {
         inetaddress = InetAddress.getByName("mc.hypixel.net.");
      } catch (UnknownHostException unknownhostexception) {
         altmanager.getLogger().warn("Failed to resolve Hypixel address");
         Minecraft.getMinecraft().addScheduledTask(() -> altmanager.getMainScreen().setStatus("Could not resolve mc.hypixel.net for the ban check."));
         return;
      }

      CountDownLatch countdownlatch = new CountDownLatch(1);
      BanCheckNetworkManager networkManager = BanCheckNetworkManager.connect(altmanager, this.createSessionObject(), inetaddress, 25565, reason -> {
         countdownlatch.countDown();
      });
      networkManager.setNetHandler(new NetHandlerLoginClient(networkManager, Minecraft.getMinecraft(), null));
      networkManager.sendPacket(new C00Handshake(47, "mc.hypixel.net.", 25565, EnumConnectionState.LOGIN));
      networkManager.sendPacket(new C00PacketLoginStart(this.createSessionObject().getProfile()));

      try {
         countdownlatch.await(5L, TimeUnit.SECONDS);
      } catch (InterruptedException interruptedexception) {
         Thread.currentThread().interrupt();
      } finally {
         networkManager.closeChannel(new net.minecraft.util.ChatComponentText("Ban check finished"));
      }
   }
}
