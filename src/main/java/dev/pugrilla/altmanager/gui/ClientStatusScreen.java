package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.gui.TextLinesWidget.Line;
import dev.pugrilla.altmanager.lunar.ClientStatusReport;
import dev.pugrilla.altmanager.lunar.IntegrationApi;
import dev.pugrilla.altmanager.lunar.LunarCosmeticCatalog;
import dev.pugrilla.altmanager.lunar.LunarLocker;
import dev.pugrilla.altmanager.storage.StorageManager;
import dev.pugrilla.altmanager.util.AltManagerUtils;
import dev.pugrilla.altmanager.util.AsyncTaskLock;
import dev.pugrilla.altmanager.util.ColorUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

/**
 * Which third-party clients have seen this account (Lunar, Badlion, Essential, LabyMod) through the client status
 * API, and the full Lunar locker through the LunarWebsocket API when it is configured. Both sources load on their
 * own; one being unavailable never hides the other.
 */
public final class ClientStatusScreen extends GuiScreen {
   private static final int LIST_TOP = 32;
   private static final int LIST_BOTTOM_MARGIN = 36;
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private final AsyncTaskLock taskLock;
   private TextLinesWidget list;
   private GuiButton backButton;
   private GuiButton reloadButton;
   private GuiButton integrationsButton;
   private boolean loadRequested;
   private volatile ClientStatusReport report;
   private volatile String reportError;
   private volatile boolean reportLoading;
   private volatile LunarLocker locker;
   private volatile String lockerError;
   private volatile boolean lockerLoading;

   public ClientStatusScreen(AltManager altManager, GuiScreen previousScreen, AbstractAccount account) {
      this.altManager = altManager;
      this.previousScreen = previousScreen;
      this.account = account;
      this.taskLock = new AsyncTaskLock(altManager, throwable -> this.mc.addScheduledTask(() -> {
         if (this.reportLoading) {
            this.reportLoading = false;
            this.reportError = "Something went wrong. Check the log for details.";
         }
         if (this.lockerLoading) {
            this.lockerLoading = false;
            this.lockerError = "Something went wrong. Check the log for details.";
         }
         this.rebuildLines();
      }));
   }

   public void initGui() {
      int center = this.width / 2;
      this.list = new TextLinesWidget(this.mc, this.width, this.height, LIST_TOP, this.height - LIST_BOTTOM_MARGIN);
      this.buttonList.clear();
      this.buttonList.add(this.backButton = new GuiButton(0, center - 151, this.height - 28, 98, 20, "Back"));
      this.buttonList.add(this.reloadButton = new GuiButton(1, center - 49, this.height - 28, 98, 20, "Reload"));
      this.buttonList.add(this.integrationsButton = new GuiButton(2, center + 53, this.height - 28, 98, 20, "Integrations..."));
      if (!this.loadRequested) {
         this.loadRequested = true;
         this.load();
      }
      this.rebuildLines();
   }

   public void updateScreen() {
      this.reloadButton.enabled = !this.reportLoading && !this.lockerLoading;
   }

   private void load() {
      StorageManager storage = this.altManager.getStorageManager();
      String statusUrl = storage.getClientStatusApiUrl();
      String statusKey = storage.getClientStatusApiKey();
      this.report = null;
      this.reportError = null;
      if (IntegrationApi.isConfigured(statusUrl, statusKey)) {
         this.reportLoading = true;
         this.taskLock.execute(() -> {
            try {
               ClientStatusReport loaded = IntegrationApi.fetchClientStatus(statusUrl, statusKey, this.account.getUuid());
               this.mc.addScheduledTask(() -> {
                  this.report = loaded;
                  this.reportLoading = false;
                  this.rebuildLines();
               });
            } catch (IOException failure) {
               this.altManager.getLogger().info("Client status lookup failed: {}", failure.getMessage());
               this.mc.addScheduledTask(() -> {
                  this.reportError = failure.getMessage();
                  this.reportLoading = false;
                  this.rebuildLines();
               });
            }
         });
      }
      String lockerUrl = storage.getLunarLockerApiUrl();
      String lockerKey = storage.getLunarLockerApiKey();
      this.locker = null;
      this.lockerError = null;
      if (IntegrationApi.isConfigured(lockerUrl, lockerKey)) {
         this.lockerLoading = true;
         this.taskLock.execute(() -> {
            LoginResult prepared = this.account.prepareSession(storage.isAutoRefreshSession(), false);
            if (!prepared.isSuccessfulLogin()) {
               this.mc.addScheduledTask(() -> {
                  this.lockerError = prepared.getResponseType().getDescription();
                  this.lockerLoading = false;
                  this.rebuildLines();
               });
               return;
            }
            try {
               LunarLocker loaded = IntegrationApi.fetchLunarLocker(lockerUrl, lockerKey, this.account.getUuid(), this.account.getAccessToken());
               this.mc.addScheduledTask(() -> {
                  this.locker = loaded;
                  this.lockerLoading = false;
                  this.rebuildLines();
               });
            } catch (IOException failure) {
               this.altManager.getLogger().info("Lunar locker lookup failed: {}", failure.getMessage());
               this.mc.addScheduledTask(() -> {
                  this.lockerError = failure.getMessage();
                  this.lockerLoading = false;
                  this.rebuildLines();
               });
            }
         });
      }
      this.rebuildLines();
   }

   private void rebuildLines() {
      if (this.list == null) {
         return;
      }
      StorageManager storage = this.altManager.getStorageManager();
      List<Line> lines = new ArrayList<>();
      boolean statusConfigured = IntegrationApi.isConfigured(storage.getClientStatusApiUrl(), storage.getClientStatusApiKey());
      boolean lockerConfigured = IntegrationApi.isConfigured(storage.getLunarLockerApiUrl(), storage.getLunarLockerApiKey());

      lines.add(header("Client status", statusConfigured ? IntegrationApi.hostOf(storage.getClientStatusApiUrl()) : null));
      if (!statusConfigured) {
         lines.add(new Line("Not set up. Add the client status API URL and key under Integrations.", ColorUtils.TEXT_MUTED, 1));
      } else if (this.reportLoading) {
         lines.add(new Line("Checking Lunar, Badlion, Essential and LabyMod...", ColorUtils.TEXT_MUTED, 1));
      } else if (this.reportError != null) {
         lines.add(new Line(this.reportError, ColorUtils.ERROR, 1));
      } else if (this.report != null) {
         for (String client : ClientStatusReport.CLIENTS) {
            this.addClientLines(lines, this.report.get(client));
         }
      }

      lines.add(new Line("", ColorUtils.TEXT_PRIMARY, 0));
      lines.add(header("Lunar locker", lockerConfigured ? IntegrationApi.hostOf(storage.getLunarLockerApiUrl()) : null));
      if (!lockerConfigured) {
         lines.add(new Line("Not set up. Run the LunarWebsocket API and add its URL and key under Integrations.", ColorUtils.TEXT_MUTED, 1));
      } else if (this.lockerLoading) {
         lines.add(new Line("Signing this account in to Lunar and reading its locker. This takes a few seconds...", ColorUtils.TEXT_MUTED, 1));
      } else if (this.lockerError != null) {
         lines.add(new Line(this.lockerError, ColorUtils.ERROR, 1));
      } else if (this.locker != null) {
         this.addLockerLines(lines, this.locker);
      }
      this.list.setLines(lines);
   }

   private static Line header(String title, String host) {
      return new Line(title + (host == null ? "" : EnumChatFormatting.DARK_GRAY + "  via " + host), ColorUtils.TEXT_PRIMARY, 0);
   }

   private void addClientLines(List<Line> lines, ClientStatusReport.Entry entry) {
      String name = ClientStatusReport.displayName(entry.getClient());
      long now = System.currentTimeMillis();
      if (entry.getDetected() == null) {
         lines.add(new Line(name + EnumChatFormatting.DARK_GRAY + " - " + EnumChatFormatting.YELLOW + "Unknown", ColorUtils.TEXT_PRIMARY, 1));
         lines.add(new Line(ClientStatusReport.describeError(entry.getError()), ColorUtils.TEXT_SECONDARY, 2));
      } else if (entry.getDetected()) {
         lines.add(new Line(name + EnumChatFormatting.DARK_GRAY + " - " + EnumChatFormatting.GREEN + "Detected", ColorUtils.TEXT_PRIMARY, 1));
      } else {
         lines.add(new Line(name + EnumChatFormatting.DARK_GRAY + " - " + EnumChatFormatting.GRAY + "Not detected", ColorUtils.TEXT_PRIMARY, 1));
      }
      if (entry.getCheckedAt() > 0L) {
         String checked = "Checked " + AltManagerUtils.formatRelativeTime(entry.getCheckedAt(), " ago") + (entry.isCached() ? " (cached" : " (fresh");
         if (entry.getCacheExpiresAt() > now) {
            checked += ", rechecks in " + AltManagerUtils.formatDurationShort(entry.getCacheExpiresAt() - now);
         }
         lines.add(new Line(checked + ")", ColorUtils.TEXT_MUTED, 2));
      }
      if ("lunar".equals(entry.getClient()) && Boolean.TRUE.equals(entry.getDetected())) {
         List<String> facts = new ArrayList<>();
         if (entry.getLogoColor() >= 0) {
            facts.add("logo " + hex(entry.getLogoColor()) + (entry.isLogoAlwaysShow() ? " (always shown)" : ""));
         }
         if (entry.getPlusColor() >= 0) {
            facts.add("Lunar+ color " + hex(entry.getPlusColor()));
         }
         if (entry.getBadgeId() > 0) {
            facts.add("badge #" + entry.getBadgeId());
         }
         if (!facts.isEmpty()) {
            lines.add(new Line(String.join(", ", facts), ColorUtils.TEXT_SECONDARY, 2));
         }
         if (entry.getCosmeticIds().isEmpty()) {
            lines.add(new Line("No cosmetics equipped in the default outfit.", ColorUtils.TEXT_SECONDARY, 2));
         } else {
            lines.add(new Line("Wearing " + entry.getCosmeticIds().size() + " cosmetic" + (entry.getCosmeticIds().size() == 1 ? "" : "s") + ":", ColorUtils.TEXT_SECONDARY, 2));
            for (int id : entry.getCosmeticIds()) {
               lines.add(new Line(LunarCosmeticCatalog.describe(id), ColorUtils.TEXT_PRIMARY, 3));
            }
         }
      }
      if ("badlion".equals(entry.getClient()) && !entry.getBadges().isEmpty()) {
         lines.add(new Line("Badges: " + String.join(", ", entry.getBadges()), ColorUtils.TEXT_SECONDARY, 2));
      }
   }

   private void addLockerLines(List<Line> lines, LunarLocker locker) {
      long now = System.currentTimeMillis();
      List<String> facts = new ArrayList<>();
      facts.add("Rank: " + locker.getRankName());
      if (locker.getLogoColor() >= 0) {
         facts.add("logo " + hex(locker.getLogoColor()));
      }
      if (locker.getPlusColor() >= 0) {
         facts.add("Lunar+ color " + hex(locker.getPlusColor()));
      }
      lines.add(new Line(String.join(EnumChatFormatting.DARK_GRAY + "  |  " + EnumChatFormatting.RESET, facts), ColorUtils.TEXT_SECONDARY, 1));
      String counts = locker.getOwned().size() + " owned, " + locker.getEquipped().size() + " equipped, " + locker.getOutfits().size()
         + " outfit" + (locker.getOutfits().size() == 1 ? "" : "s");
      if (locker.getOwnedEmotes() >= 0) {
         counts += ", " + locker.getOwnedEmotes() + " emote" + (locker.getOwnedEmotes() == 1 ? "" : "s");
      }
      lines.add(new Line(counts, ColorUtils.TEXT_SECONDARY, 1));
      if (locker.hasAllCosmetics()) {
         lines.add(new Line("This account is flagged as owning every cosmetic.", ColorUtils.SUCCESS, 1));
      }
      lines.add(new Line("Equipped (" + locker.getEquipped().size() + ")", ColorUtils.TEXT_PRIMARY, 1));
      if (locker.getEquipped().isEmpty()) {
         lines.add(new Line("Nothing equipped in the active outfit.", ColorUtils.TEXT_MUTED, 2));
      }
      for (LunarLocker.Cosmetic cosmetic : locker.getEquipped()) {
         lines.add(new Line(cosmetic.getName(), ColorUtils.TEXT_PRIMARY, 2));
      }
      if (!locker.getOutfits().isEmpty()) {
         lines.add(new Line("Outfits (" + locker.getOutfits().size() + ")", ColorUtils.TEXT_PRIMARY, 1));
         for (LunarLocker.Outfit outfit : locker.getOutfits()) {
            lines.add(new Line(outfit.getName() + EnumChatFormatting.DARK_GRAY + "  " + outfit.getCosmeticCount() + " cosmetic"
               + (outfit.getCosmeticCount() == 1 ? "" : "s") + (outfit.isFavorite() ? EnumChatFormatting.GOLD + "  favorite" : ""), ColorUtils.TEXT_PRIMARY, 2));
         }
      }
      lines.add(new Line("Owned (" + locker.getOwned().size() + ")", ColorUtils.TEXT_PRIMARY, 1));
      if (locker.getOwned().isEmpty()) {
         lines.add(new Line("This account owns no Lunar cosmetics.", ColorUtils.TEXT_MUTED, 2));
      }
      for (LunarLocker.Cosmetic cosmetic : locker.getOwned()) {
         String suffix = "";
         int color = ColorUtils.TEXT_PRIMARY;
         if (cosmetic.getExpiresAt() > 0L) {
            if (cosmetic.getExpiresAt() <= now) {
               suffix = EnumChatFormatting.RED + "  expired";
               color = ColorUtils.TEXT_MUTED;
            } else {
               suffix = EnumChatFormatting.GOLD + "  expires in " + AltManagerUtils.formatDurationShort(cosmetic.getExpiresAt() - now);
            }
         }
         lines.add(new Line(cosmetic.getName() + suffix, color, 2));
      }
   }

   private static String hex(int rgb) {
      return String.format("#%06X", rgb & 0xFFFFFF);
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawDefaultBackground();
      this.list.drawScreen(mouseX, mouseY, partialTicks);
      int center = this.width / 2;
      this.drawCenteredString(this.fontRendererObj, "Clients and cosmetics of " + EnumChatFormatting.GRAY + this.account.getUsername(), center, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, "Detection reflects the last check, not live presence. Cached results can be up to a day old.", center, 20, ColorUtils.TEXT_SECONDARY);
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.integrationsButton.isMouseOver()) {
         this.drawCreativeTabHoveringText("Set the API URLs and keys used by this screen.", mouseX, mouseY);
      }
   }

   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      this.list.handleMouseInput();
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_ESCAPE) {
         this.mc.displayGuiScreen(this.previousScreen);
      }
   }

   protected void actionPerformed(GuiButton button) throws IOException {
      if (button == this.backButton) {
         this.mc.displayGuiScreen(this.previousScreen);
      } else if (button == this.reloadButton) {
         this.load();
      } else if (button == this.integrationsButton) {
         this.loadRequested = false;
         this.mc.displayGuiScreen(new IntegrationsScreen(this.altManager, this));
      }
   }
}
