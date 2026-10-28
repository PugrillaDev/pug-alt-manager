package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

public final class PlayerHeadRenderer {
   private final String username;
   private final UUID uuid;
   private final AltManager altManager;
   private ResourceLocation skinResource;

   public PlayerHeadRenderer(String username, UUID uuid, AltManager manager) {
      this.username = username;
      this.uuid = uuid;
      this.altManager = manager;
   }

   public void drawHead(int x, int y) {
      this.drawHead(x, y, 32);
   }

   public void drawHead(int x, int y, int size) {
      drawFace(this.skinResource, this.uuid, x, y, size);
   }

   /**
    * Draws the face and hat layers of a skin at full opacity. The row background is faded instead of the head so
    * opaque hat pixels never become translucent and reveal the face underneath.
    */
   public static void drawFace(ResourceLocation skin, UUID uuid, int x, int y, int size) {
      Gui.drawRect(x, y, x + size, y + size, 0xA0202020);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.enableBlend();
      ResourceLocation texture = skin != null ? skin : uuid != null ? DefaultPlayerSkin.getDefaultSkin(uuid) : DefaultPlayerSkin.getDefaultSkinLegacy();
      Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
      Gui.drawScaledCustomSizeModalRect(x, y, 8.0F, 8.0F, 8, 8, size, size, 64.0F, 64.0F);
      Gui.drawScaledCustomSizeModalRect(x, y, 40.0F, 8.0F, 8, 8, size, size, 64.0F, 64.0F);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.disableBlend();
   }

   public void ensureSkinDownloaded() {
      this.skinResource = this.altManager.getPlayerHeadCache().get(this.uuid, this.username);
   }

   public void resetSkin() {
      this.altManager.getPlayerHeadCache().invalidate(this.uuid);
   }
}
