package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.LoginResult;
import dev.pugrilla.altmanager.auth.MinecraftServicesApi;
import dev.pugrilla.altmanager.skin.ProfileCape;
import dev.pugrilla.altmanager.util.AsyncTaskLock;
import dev.pugrilla.altmanager.util.ColorUtils;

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
   private static final int CARD_WIDTH = 10 * CAPE_SCALE + 16;
   private static final int CARD_HEIGHT = 16 * CAPE_SCALE + 26;
   private static final int CARD_GAP = 8;
   private static final int GRID_TOP = 46;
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
      int center = this.width / 2;
      this.buttonList.clear();
      this.buttonList.add(this.removeButton = new GuiButton(2, center - 100, this.height - 52, 200, 20, "Stop wearing a cape"));
      this.buttonList.add(this.backButton = new GuiButton(0, center - 100, this.height - 28, 98, 20, "Back"));
      this.buttonList.add(this.reloadButton = new GuiButton(1, center + 2, this.height - 28, 98, 20, "Reload"));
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
      this.drawDefaultBackground();
      int center = this.width / 2;
      this.drawCenteredString(this.fontRendererObj, "Capes of " + EnumChatFormatting.GRAY + this.account.getUsername(), center, 9, ColorUtils.TEXT_PRIMARY);
      this.drawCenteredString(this.fontRendererObj, "Click a cape to wear it. Other players see the change after you rejoin a server.", center, 22, ColorUtils.TEXT_SECONDARY);
      if (!this.loaded) {
         this.drawCenteredString(this.fontRendererObj, "Loading capes...", center, GRID_TOP + 20, ColorUtils.TEXT_MUTED);
      } else if (this.loadError != null) {
         this.drawCenteredString(this.fontRendererObj, this.loadError, center, GRID_TOP + 20, ColorUtils.ERROR);
      } else if (this.capes.isEmpty()) {
         this.drawCenteredString(this.fontRendererObj, "This account owns no capes.", center, GRID_TOP + 20, ColorUtils.TEXT_MUTED);
      } else {
         this.drawCards(mouseX, mouseY);
      }
      this.statusRenderer.draw(center, this.height - 64);
      super.drawScreen(mouseX, mouseY, partialTicks);
      if (this.removeButton.isMouseOver() && this.removeButton.enabled) {
         this.drawCreativeTabHoveringText("Unequips the active cape. The capes stay owned and can be worn again later.", mouseX, mouseY);
      }
   }

   private int columns() {
      return Math.max(1, Math.min(this.capes.size(), (this.width - 20) / (CARD_WIDTH + CARD_GAP)));
   }

   private int cardX(int index) {
      int columns = this.columns();
      int gridWidth = columns * (CARD_WIDTH + CARD_GAP) - CARD_GAP;
      return this.width / 2 - gridWidth / 2 + (index % columns) * (CARD_WIDTH + CARD_GAP);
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
      int bottomLimit = this.height - 70;
      for (int i = 0; i < this.capes.size(); i++) {
         ProfileCape cape = this.capes.get(i);
         int x = this.cardX(i);
         int y = this.cardY(i);
         if (y + CARD_HEIGHT > bottomLimit) {
            break;
         }
         int background = cape.isActive() ? ColorUtils.rgba(97, 201, 130, 40) : ColorUtils.rgba(0, 0, 0, hovered == i ? 140 : 90);
         Gui.drawRect(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, background);
         if (cape.isActive() || hovered == i) {
            int border = cape.isActive() ? ColorUtils.ACCENT : ColorUtils.rgba(255, 255, 255, 90);
            Gui.drawRect(x, y, x + CARD_WIDTH, y + 1, border);
            Gui.drawRect(x, y + CARD_HEIGHT - 1, x + CARD_WIDTH, y + CARD_HEIGHT, border);
            Gui.drawRect(x, y, x + 1, y + CARD_HEIGHT, border);
            Gui.drawRect(x + CARD_WIDTH - 1, y, x + CARD_WIDTH, y + CARD_HEIGHT, border);
         }
         int capeX = x + (CARD_WIDTH - 10 * CAPE_SCALE) / 2;
         ResourceLocation texture = this.textures.get(cape.getId());
         if (texture != null) {
            PlayerSkinRenderer.drawCape(texture, capeX, y + 6, CAPE_SCALE);
         } else {
            this.drawCenteredString(this.fontRendererObj, "...", x + CARD_WIDTH / 2, y + 6 + 8 * CAPE_SCALE - 4, ColorUtils.TEXT_MUTED);
         }
         String alias = this.fontRendererObj.trimStringToWidth(cape.getAlias(), (CARD_WIDTH - 4) * 2);
         AltManagerScreen main = this.altManager.getMainScreen();
         float aliasWidth = this.fontRendererObj.getStringWidth(alias) / 2.0F;
         main.drawSmallStringWithShadow(alias, x + CARD_WIDTH / 2.0F - aliasWidth, y + 6 + 16 * CAPE_SCALE + 4, ColorUtils.TEXT_PRIMARY);
         String state = cape.isActive() ? "WEARING" : (hovered == i ? "click to wear" : "");
         if (!state.isEmpty()) {
            float stateWidth = this.fontRendererObj.getStringWidth(state) / 2.0F;
            main.drawSmallStringWithShadow(state, x + CARD_WIDTH / 2.0F - stateWidth, y + 6 + 16 * CAPE_SCALE + 12,
               cape.isActive() ? ColorUtils.ACCENT : ColorUtils.TEXT_SECONDARY);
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
