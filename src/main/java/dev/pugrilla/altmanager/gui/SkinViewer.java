package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.skin.PlayerHeadCache;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * NameMC-style 3D skin viewer: the vanilla player model posed directly (no entity or world needed), drawn on a
 * checkered stage, rotated by dragging, with play/pause for the walk cycle and a cape toggle.
 */
public final class SkinViewer {
   private static final ModelPlayer CLASSIC = new ModelPlayer(0.0F, false);
   private static final ModelPlayer SLIM = new ModelPlayer(0.0F, true);
   private static final int BUTTON = 16;
   private static final java.nio.FloatBuffer AMBIENT = org.lwjgl.BufferUtils.createFloatBuffer(4);

   private float yaw = -25.0F;
   private float pitch = 8.0F;
   private boolean animating = true;
   private boolean showCape = true;
   private boolean dragging;
   private int lastMouseX;
   private int lastMouseY;
   private float walkTime;
   private long lastFrame = System.currentTimeMillis();
   private int left;
   private int top;
   private int right;
   private int bottom;

   /** Draws the stage, model and controls into the given rectangle. */
   public void draw(int left, int top, int right, int bottom, ResourceLocation skin, boolean slim, ResourceLocation cape, int mouseX, int mouseY) {
      this.left = left;
      this.top = top;
      this.right = right;
      this.bottom = bottom;
      long now = System.currentTimeMillis();
      float delta = Math.min(100L, now - this.lastFrame) / 1000.0F;
      this.lastFrame = now;
      if (this.animating) {
         this.walkTime += delta;
      }
      if (this.dragging) {
         if (Mouse.isButtonDown(0)) {
            // The model's depth axis is mirrored (scale z by -S), which reverses rotation: subtracting the yaw
            // and adding the pitch makes the model follow the cursor like a grabbed object.
            this.yaw -= (mouseX - this.lastMouseX) * 1.6F;
            this.pitch = MathHelper.clamp_float(this.pitch + (mouseY - this.lastMouseY) * 1.2F, -35.0F, 35.0F);
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
         } else {
            this.dragging = false;
         }
      }

      // Stage: rounded well with a faint checkerboard, like NameMC's viewer.
      Ui.rounded(left, top, right, bottom, 5, Ui.INSET);
      Ui.scissor(left + 1, top + 1, right - 1, bottom - 1);
      int cell = 10;
      for (int y = top; y < bottom; y += cell) {
         for (int x = left; x < right; x += cell) {
            if (((x - left) / cell + (y - top) / cell) % 2 == 0) {
               Ui.rect(x, y, Math.min(x + cell, right), Math.min(y + cell, bottom), 0x0AFFFFFF);
            }
         }
      }
      Ui.gradient(left, bottom - 40, right, bottom, 0x00B7A4F4, 0x14B7A4F4);
      Ui.endScissor();
      float floorY = bottom - 14;
      float centerX = (left + right) / 2.0F;
      Ui.rounded(centerX - 22, floorY - 2, centerX + 22, floorY + 3, 2.5F, 0x30000000);

      float height = bottom - top - 26;
      float pixel = Math.max(1.0F, Math.min(height / 34.0F, (right - left - 16) / 22.0F));
      this.renderModel(centerX, floorY - 16.0F * pixel, pixel, skin, slim, this.showCape ? cape : null);

      boolean hovered = mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
      if (hovered && !this.dragging) {
         Ui.text("Drag to rotate", left + 8, bottom - 13, Ui.DIM);
      }
      // Controls in the top-right corner of the stage.
      this.drawButton(this.animating ? Ui.Icon.PAUSE : Ui.Icon.PLAY, this.buttonX(0), top + 6, mouseX, mouseY, false);
      if (cape != null) {
         this.drawButton(Ui.Icon.CAPE, this.buttonX(1), top + 6, mouseX, mouseY, this.showCape);
      }
   }

   private int buttonX(int index) {
      return this.right - 6 - BUTTON - index * (BUTTON + 4);
   }

   private void drawButton(Ui.Icon icon, int x, int y, int mouseX, int mouseY, boolean on) {
      boolean hovered = mouseX >= x && mouseX < x + BUTTON && mouseY >= y && mouseY < y + BUTTON;
      Ui.rounded(x, y, x + BUTTON, y + BUTTON, 4, on ? 0x40B7A4F4 : hovered ? 0xCC2A2F3C : 0xB01C2029);
      Ui.icon(icon, x + 4, y + 4, 8, on ? Ui.ACCENT : hovered ? Ui.TEXT : Ui.MUTED);
   }

   /** Returns true when the click landed on the viewer and was handled. */
   public boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (button != 0 || mouseX < this.left || mouseX >= this.right || mouseY < this.top || mouseY >= this.bottom) {
         return false;
      }
      int buttonTop = this.top + 6;
      if (mouseY >= buttonTop && mouseY < buttonTop + BUTTON) {
         if (mouseX >= this.buttonX(0) && mouseX < this.buttonX(0) + BUTTON) {
            this.animating = !this.animating;
            return true;
         }
         if (mouseX >= this.buttonX(1) && mouseX < this.buttonX(1) + BUTTON) {
            this.showCape = !this.showCape;
            return true;
         }
      }
      this.dragging = true;
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      return true;
   }

   public void mouseReleased() {
      this.dragging = false;
   }

   private void renderModel(float x, float y, float pixel, ResourceLocation skin, boolean slim, ResourceLocation cape) {
      ModelPlayer model = slim ? SLIM : CLASSIC;
      this.pose(model);
      Minecraft minecraft = Minecraft.getMinecraft();
      GlStateManager.pushMatrix();
      GlStateManager.enableColorMaterial();
      GlStateManager.translate(x, y, 150.0F);
      float scale = pixel * 16.0F;
      // GUI space has y pointing down like model space; mirroring z keeps the front facing the viewer.
      GlStateManager.scale(scale, scale, -scale);
      GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
      RenderHelper.enableStandardItemLighting();
      // Brighter ambient than vanilla's inventory preview, for an evenly lit showcase like NameMC.
      AMBIENT.clear();
      AMBIENT.put(0.62F).put(0.62F).put(0.62F).put(1.0F).flip();
      GL11.glLightModel(GL11.GL_LIGHT_MODEL_AMBIENT, AMBIENT);
      GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
      GlStateManager.rotate(this.pitch, 1.0F, 0.0F, 0.0F);
      GlStateManager.rotate(this.yaw, 0.0F, 1.0F, 0.0F);
      GlStateManager.translate(0.0F, -0.5F, 0.0F);
      GlStateManager.enableRescaleNormal();
      GlStateManager.enableDepth();
      GlStateManager.depthMask(true);
      GlStateManager.disableCull();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.enableAlpha();
      GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      float unit = 0.0625F;

      minecraft.getTextureManager().bindTexture(skin != null ? skin : DefaultPlayerSkin.getDefaultSkinLegacy());
      model.bipedHead.render(unit);
      model.bipedBody.render(unit);
      model.bipedRightArm.render(unit);
      model.bipedLeftArm.render(unit);
      model.bipedRightLeg.render(unit);
      model.bipedLeftLeg.render(unit);
      model.bipedHeadwear.render(unit);
      model.bipedBodyWear.render(unit);
      model.bipedRightArmwear.render(unit);
      model.bipedLeftArmwear.render(unit);
      model.bipedRightLegwear.render(unit);
      model.bipedLeftLegwear.render(unit);

      if (cape != null) {
         minecraft.getTextureManager().bindTexture(cape);
         GlStateManager.pushMatrix();
         GlStateManager.translate(0.0F, 0.0F, 0.125F);
         float sway = this.animating ? 4.0F + MathHelper.sin(this.walkTime * 7.0F) * 3.0F : 0.0F;
         GlStateManager.rotate(6.0F + sway, 1.0F, 0.0F, 0.0F);
         GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
         model.renderCape(unit);
         GlStateManager.popMatrix();
      }

      GlStateManager.enableCull();
      GlStateManager.disableRescaleNormal();
      GlStateManager.popMatrix();
      RenderHelper.disableStandardItemLighting();
      GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
      GlStateManager.disableTexture2D();
      GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
      GlStateManager.disableDepth();
      // The model wrote depth; clear it so flat UI drawn afterwards is never hidden behind it.
      GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
   }

   /** Walk cycle and idle sway, using the same formulas as the vanilla biped so it moves like in game. */
   private void pose(ModelPlayer model) {
      float swing = this.walkTime * 4.5F;
      float amount = this.animating ? 0.42F : 0.0F;
      float age = this.walkTime * 20.0F;
      reset(model.bipedHead);
      reset(model.bipedBody);
      reset(model.bipedRightArm);
      reset(model.bipedLeftArm);
      reset(model.bipedRightLeg);
      reset(model.bipedLeftLeg);
      model.bipedRightArm.rotateAngleX = MathHelper.cos(swing * 0.6662F + (float)Math.PI) * 2.0F * amount * 0.5F;
      model.bipedLeftArm.rotateAngleX = MathHelper.cos(swing * 0.6662F) * 2.0F * amount * 0.5F;
      model.bipedRightLeg.rotateAngleX = MathHelper.cos(swing * 0.6662F) * 1.4F * amount;
      model.bipedLeftLeg.rotateAngleX = MathHelper.cos(swing * 0.6662F + (float)Math.PI) * 1.4F * amount;
      model.bipedRightArm.rotateAngleZ = MathHelper.cos(age * 0.09F) * 0.05F + 0.05F;
      model.bipedLeftArm.rotateAngleZ = -(MathHelper.cos(age * 0.09F) * 0.05F + 0.05F);
      model.bipedRightArm.rotateAngleX += MathHelper.sin(age * 0.067F) * 0.05F;
      model.bipedLeftArm.rotateAngleX -= MathHelper.sin(age * 0.067F) * 0.05F;
      model.bipedHead.rotateAngleX = this.animating ? MathHelper.sin(age * 0.05F) * 0.04F : 0.0F;
      ModelBase.copyModelAngles(model.bipedHead, model.bipedHeadwear);
      ModelBase.copyModelAngles(model.bipedBody, model.bipedBodyWear);
      ModelBase.copyModelAngles(model.bipedRightArm, model.bipedRightArmwear);
      ModelBase.copyModelAngles(model.bipedLeftArm, model.bipedLeftArmwear);
      ModelBase.copyModelAngles(model.bipedRightLeg, model.bipedRightLegwear);
      ModelBase.copyModelAngles(model.bipedLeftLeg, model.bipedLeftLegwear);
   }

   private static void reset(ModelRenderer part) {
      part.rotateAngleX = 0.0F;
      part.rotateAngleY = 0.0F;
      part.rotateAngleZ = 0.0F;
   }

   /** Picks the cape to show: the Mojang one worn now, otherwise the OptiFine one. */
   public static ResourceLocation capeFor(PlayerHeadCache.Textures textures, dev.pugrilla.altmanager.skin.CapeService.OptifineCape optifine) {
      if (textures.getCape() != null) {
         return textures.getCape();
      }
      return optifine != null && optifine.isAvailable() ? optifine.getLocation() : null;
   }
}
