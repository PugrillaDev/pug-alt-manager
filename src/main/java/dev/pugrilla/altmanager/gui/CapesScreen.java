package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.skin.ProfileCape;
import dev.pugrilla.altmanager.util.AsyncTaskLock;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

/**
 * Every official cape the account owns (Migrator, Vanilla, anniversary and event capes, ...). Mojang only serves
 * the active cape through the session server, so this screen reads the profile endpoint with the account token
 * and lets the player switch which cape is worn.
 */
public final class CapesScreen extends GuiScreen {
   private static final int CAPE_SCALE = 3;
   private static final int CARD_WIDTH = 80;
   private static final int CARD_HEIGHT = 16 * CAPE_SCALE + 42;
   private static final int CARD_GAP = 10;
   private static final int PAGE_WIDTH = 760;
   private static final int GRID_TOP = UiPage.CONTENT_TOP + UiPage.CARD_TITLE_WITH_DESCRIPTION + 6;
   private final AltManager altManager;
   private final GuiScreen previousScreen;
   private final AbstractAccount account;
   private final StatusMessageRenderer statusRenderer = new StatusMessageRenderer();
   private final AsyncTaskLock taskLock;
   private final Map<String, ResourceLocation> textures = new HashMap<>();
   private List<ProfileCape> capes = Collections.emptyList();
   private boolean loaded;
   private boolean loadRequested;
   private String loadError;
   private GuiButton backButton;
   private GuiButton reloadButton;
   private GuiButton removeButton;

   public CapesScreen(AltManager altManager, GuiScreen previousScreen, AbstractAccount account) {
      this.altManager = altManager;
      this.previousScreen = previousScreen;
      this.account = account;
      this.taskLock = new AsyncTaskLock(altManager, throwable -> this.statusRenderer.setStatus("Something went wrong. Check the log for details.", 5000));
   }

   public void initGui() {
      this.fontRendererObj = Ui.font();
      int right = UiPage.left(this, PAGE_WIDTH) + UiPage.width(this, PAGE_WIDTH);
      this.buttonList.clear();
      this.buttonList.add(this.backButton = UiPage.backButton(0, this));
      this.buttonList.add(this.removeButton = new UiButton(2, right - 14 - 92 - 6 - 120, UiPage.CONTENT_TOP + 12, 120, 18, "Stop wearing a cape"));
      this.buttonList.add(this.reloadButton = new UiButton(1, right - 14 - 92, UiPage.CONTENT_TOP + 12, 92, 18, "Reload").ghost().icon(Ui.Icon.SORT));
      if (!this.loadRequested) {
         this.loadRequested = true;
         this.load();
      }
      this.setButtonStates();
   }

   private void setButtonStates() {
      boolean busy = this.taskLock.isLocked();
      this.backButton.enabled = !busy;
      this.reloadButton.enabled = !busy;
      this.removeButton.enabled = !busy && this.loaded && this.activeCape() != null;
   }

   private ProfileCape activeCape() {
      for (ProfileCape cape : this.capes) {
         if (cape.isActive()) {
            return cape;
         }
      }
      return null;
   }

   public void updateScreen() {
      this.setButtonStates();
   }

   private void load() {
      this.loaded = false;
      this.loadError = null;
      this.taskLock.execute(() -> {
         LoginResult prepared = this.account.prepareSession(this.altManager.getStorageManager().isAutoRefreshSession(), false);
         if (!prepared.isSuccessfulLogin()) {
            this.fail(prepared.getResponseType().getDescription());
            return;
         }
         MinecraftServicesApi.CapesResponse response = MinecraftServicesApi.getCapes(this.account.getAccessToken());
         if (response.status != 200) {
            this.fail(describeStatus(response.status, "Could not load the capes"));
            return;
         }
         this.mc.addScheduledTask(() -> {
            this.capes = response.capes;
            this.loaded = true;
            for (ProfileCape cape : response.capes) {
               this.loadTexture(cape);
            }
         });
      });
   }

   private void fail(String message) {
      this.mc.addScheduledTask(() -> {
         this.loadError = message;
         this.loaded = true;
      });
   }

   /** Textures come from textures.minecraft.net through the skin manager, which caches them by hash on disk. */
   private void loadTexture(ProfileCape cape) {
      if (!this.textures.containsKey(cape.getId())) {
         this.mc.getSkinManager().loadSkin(new MinecraftProfileTexture(cape.getUrl(), Collections.emptyMap()), Type.CAPE,
            (type, location, texture) -> this.textures.put(cape.getId(), location));
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiPage.chrome(this, this.account.getUsername(), "Capes");
      int left = UiPage.left(this, PAGE_WIDTH);
      int right = left + UiPage.width(this, PAGE_WIDTH);
      int rows = this.capes.isEmpty() ? 1 : (this.capes.size() + this.columns() - 1) / this.columns();
      int bottom = Math.min(this.height - 12, GRID_TOP + rows * (CARD_HEIGHT + CARD_GAP) + 8);
      if (!this.loaded || this.loadError != null || this.capes.isEmpty()) {
         bottom = GRID_TOP + 70;
      }
      UiPage.card(left, UiPage.CONTENT_TOP, right, bottom, "Owned capes", "Click one to wear it. Others see the change after you rejoin.");
      int center = (left + right) / 2;
      if (!this.loaded) {
         Ui.textCentered("Loading capes\u2026", center, GRID_TOP + 24, Ui.DIM);
      } else if (this.loadError != null) {
         Ui.textCentered(this.loadError, center, GRID_TOP + 24, Ui.DANGER);
      } else if (this.capes.isEmpty()) {
         Ui.textCentered("This account owns no capes.", center, GRID_TOP + 24, Ui.DIM);
      } else {
         this.drawCards(mouseX, mouseY);
      }
      super.drawScreen(mouseX, mouseY, partialTicks);
      this.statusRenderer.drawFooter(this.width / 2, this.height - 24, this.width - 40);
   }

   private int columns() {
      int inner = UiPage.width(this, PAGE_WIDTH) - 28;
      return Math.max(1, (inner + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
   }

   private int cardX(int index) {
      return UiPage.left(this, PAGE_WIDTH) + 14 + (index % this.columns()) * (CARD_WIDTH + CARD_GAP);
   }

   private int cardY(int index) {
      return GRID_TOP + (index / this.columns()) * (CARD_HEIGHT + CARD_GAP);
   }

   private int cardAt(int mouseX, int mouseY) {
      for (int i = 0; i < this.capes.size(); i++) {
         int x = this.cardX(i);
         int y = this.cardY(i);
         if (mouseX >= x && mouseX < x + CARD_WIDTH && mouseY >= y && mouseY < y + CARD_HEIGHT) {
            return i;
         }
      }
      return -1;
   }

   private void drawCards(int mouseX, int mouseY) {
      int hovered = this.cardAt(mouseX, mouseY);
      int bottomLimit = this.height - 14;
      for (int i = 0; i < this.capes.size(); i++) {
         ProfileCape cape = this.capes.get(i);
         int x = this.cardX(i);
         int y = this.cardY(i);
         if (y + CARD_HEIGHT > bottomLimit) {
            break;
         }
         boolean active = cape.isActive();
         Ui.rounded(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, 5, active ? Ui.SELECTED : hovered == i ? Ui.HOVER : Ui.INSET);
         if (active) {
            Ui.outline(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, 4, 0x80B7A4F4);
         }
         int capeX = x + (CARD_WIDTH - 10 * CAPE_SCALE) / 2;
         ResourceLocation texture = this.textures.get(cape.getId());
         if (texture != null) {
            PlayerSkinRenderer.drawCape(texture, capeX, y + 8, CAPE_SCALE);
         } else {
            Ui.textCentered("\u2026", x + CARD_WIDTH / 2.0F, y + 8 + 8 * CAPE_SCALE - 4, Ui.DIM);
         }
         Ui.textCentered(Ui.fit(cape.getAlias(), CARD_WIDTH - 8), x + CARD_WIDTH / 2.0F, y + 16 * CAPE_SCALE + 14, Ui.TEXT);
         if (active) {
            float chipWidth = Ui.width("WEARING") + 8;
            Ui.chip("WEARING", x + (CARD_WIDTH + chipWidth) / 2.0F, y + 16 * CAPE_SCALE + 26, Ui.ACCENT, true);
         } else if (hovered == i) {
            Ui.textCentered("Click to wear", x + CARD_WIDTH / 2.0F, y + 16 * CAPE_SCALE + 27, Ui.MUTED);
         }
      }
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
      super.mouseClicked(mouseX, mouseY, button);
      if (button != 0 || !this.loaded || this.loadError != null || this.taskLock.isLocked()) {
         return;
      }
      int index = this.cardAt(mouseX, mouseY);
      if (index >= 0 && !this.capes.get(index).isActive()) {
         this.wear(this.capes.get(index));
      }
   }

   private void wear(ProfileCape cape) {
      this.taskLock.execute(() -> {
         int status = MinecraftServicesApi.setActiveCape(this.account.getAccessToken(), cape.getId());
         if (status == 200) {
            this.applyActive(cape.getId());
            this.setStatus(EnumChatFormatting.GREEN + "Now wearing the " + cape.getAlias() + " cape.");
         } else {
            this.setStatus(describeStatus(status, "Could not change the cape"));
         }
      });
   }

   private void removeCape() {
      this.taskLock.execute(() -> {
         int status = MinecraftServicesApi.removeActiveCape(this.account.getAccessToken());
         if (status == 200) {
            this.applyActive(null);
            this.setStatus(EnumChatFormatting.GREEN + "No cape is worn now.");
         } else {
            this.setStatus(describeStatus(status, "Could not remove the cape"));
         }
      });
   }

   private void applyActive(String activeId) {
      this.mc.addScheduledTask(() -> {
         List<ProfileCape> updated = new ArrayList<>(this.capes.size());
         for (ProfileCape cape : this.capes) {
            updated.add(cape.withActive(cape.getId().equals(activeId)));
         }
         this.capes = Collections.unmodifiableList(updated);
      });
      this.altManager.getThreadPool().execute(() -> {
         try {
            Thread.sleep(1500L);
         } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
         }
         this.mc.addScheduledTask(() -> this.altManager.getPlayerHeadCache().invalidate(this.account.getUuid()));
      });
   }

   private static String describeStatus(int status, String action) {
      switch (status) {
         case -1:
            return "Could not reach the Minecraft profile service.";
         case 401:
            return "This session is invalid. Refresh the account and try again.";
         case 403:
            return action + ": this account does not own that cape.";
         case 404:
            return "This account has no Minecraft profile.";
         case 429:
            return "Too many requests. Try again later.";
         default:
            return action + " (HTTP " + status + ").";
      }
   }

   private void setStatus(String message) {
      this.statusRenderer.setStatus(message, 4000);
   }

   protected void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == Keyboard.KEY_ESCAPE && this.backButton.enabled) {
         this.mc.displayGuiScreen(this.previousScreen);
      }
   }

   protected void actionPerformed(GuiButton button) throws IOException {
      if (button == this.backButton) {
         this.mc.displayGuiScreen(this.previousScreen);
      } else if (button == this.reloadButton) {
         this.load();
      } else if (button == this.removeButton) {
         this.removeCape();
      }
      this.setButtonStates();
   }
}
