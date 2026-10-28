package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.skin.CapeService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

/** Flat front views of skins and capes drawn straight from their textures, so no entity is needed. */
public final class PlayerSkinRenderer {
   private PlayerSkinRenderer() {
   }

   /** Width in pixels of the front view at the given scale. */
   public static int frontWidth(int scale) {
      return 16 * scale;
   }

   /** Height in pixels of the front view at the given scale. */
   public static int frontHeight(int scale) {
      return 32 * scale;
   }

   /**
    * Draws the player's front: head, body, arms and legs, each with its overlay layer. The skin manager already
    * converts legacy 64x32 skins to the 64x64 layout, so one set of coordinates covers every skin.
    */
   public static void drawFront(ResourceLocation skin, boolean slim, int x, int y, int scale) {
      Minecraft.getMinecraft().getTextureManager().bindTexture(skin != null ? skin : DefaultPlayerSkin.getDefaultSkinLegacy());
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.enableBlend();
      int armWidth = slim ? 3 : 4;
      int armOffset = slim ? 1 : 0;
      // head + hat
      part(x + 4 * scale, y, 8, 8, 8, 8, scale);
      part(x + 4 * scale, y, 40, 8, 8, 8, scale);
      // body + jacket
      part(x + 4 * scale, y + 8 * scale, 20, 20, 8, 12, scale);
      part(x + 4 * scale, y + 8 * scale, 20, 36, 8, 12, scale);
      // right arm (viewer's left) + sleeve
      part(x + armOffset * scale, y + 8 * scale, 44, 20, armWidth, 12, scale);
      part(x + armOffset * scale, y + 8 * scale, 44, 36, armWidth, 12, scale);
      // left arm (viewer's right) + sleeve
      part(x + 12 * scale, y + 8 * scale, 36, 52, armWidth, 12, scale);
      part(x + 12 * scale, y + 8 * scale, 52, 52, armWidth, 12, scale);
      // right leg + pants
      part(x + 4 * scale, y + 20 * scale, 4, 20, 4, 12, scale);
      part(x + 4 * scale, y + 20 * scale, 4, 36, 4, 12, scale);
      // left leg + pants
      part(x + 8 * scale, y + 20 * scale, 20, 52, 4, 12, scale);
      part(x + 8 * scale, y + 20 * scale, 4, 52, 4, 12, scale);
      GlStateManager.disableBlend();
   }

   private static void part(int x, int y, int u, int v, int width, int height, int scale) {
      Gui.drawScaledCustomSizeModalRect(x, y, u, v, width, height, width * scale, height * scale, 64.0F, 64.0F);
   }

   /** Draws the outer face of a 64x32 Mojang cape texture (10x16 at 1,1). */
   public static void drawCape(ResourceLocation cape, int x, int y, int scale) {
      drawCape(cape, 64, 32, x, y, scale);
   }

   public static void drawCape(CapeService.OptifineCape cape, int x, int y, int scale) {
      drawCape(cape.getLocation(), cape.getTextureWidth(), cape.getTextureHeight(), x, y, scale);
   }

   private static void drawCape(ResourceLocation cape, int textureWidth, int textureHeight, int x, int y, int scale) {
      Minecraft.getMinecraft().getTextureManager().bindTexture(cape);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.enableBlend();
      float unit = textureWidth / 64.0F;
      Gui.drawScaledCustomSizeModalRect(x, y, unit, unit, Math.round(10 * unit), Math.round(16 * unit), 10 * scale, 16 * scale, textureWidth, textureHeight);
      GlStateManager.disableBlend();
   }
}
