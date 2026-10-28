package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.AltManager;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;

/** A 20x20 vanilla-styled button that shows the head of the account Minecraft is currently signed in as. */
public final class HeadButton extends GuiButton {
   private final AltManager altManager;

   public HeadButton(int id, int x, int y, AltManager manager) {
      super(id, x, y, 20, 20, "");
      this.altManager = manager;
   }

   @Override
   public void drawButton(Minecraft mc, int mouseX, int mouseY) {
      if (!this.visible) {
         return;
      }
      mc.getTextureManager().bindTexture(buttonTextures);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
      int state = this.getHoverState(this.hovered);
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.blendFunc(770, 771);
      this.drawTexturedModalRect(this.xPosition, this.yPosition, 0, 46 + state * 20, this.width / 2, this.height);
      this.drawTexturedModalRect(this.xPosition + this.width / 2, this.yPosition, 200 - this.width / 2, 46 + state * 20, this.width / 2, this.height);
      drawCurrentSessionHead(this.altManager, this.xPosition + 2, this.yPosition + 2, 16);
      this.mouseDragged(mc, mouseX, mouseY);
   }

   /** Draws the head of Minecraft's current session; falls back to the default skin for offline names. */
   public static void drawCurrentSessionHead(AltManager manager, int x, int y, int size) {
      Session session = Minecraft.getMinecraft().getSession();
      UUID uuid = session.getProfile().getId();
      ResourceLocation skin = uuid == null ? null : manager.getPlayerHeadCache().get(uuid, session.getUsername());
      PlayerHeadRenderer.drawFace(skin, uuid, x, y, size);
   }
}
