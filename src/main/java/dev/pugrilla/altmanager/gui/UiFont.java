package dev.pugrilla.altmanager.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * Anti-aliased TrueType text (Inter, as in the Pugrilla client) behind the vanilla {@link FontRenderer} API, so text
 * fields, centered titles and tooltips pick it up without call-site changes. Glyphs are rasterized at the current GUI
 * scale and redrawn from one linear-filtered atlas; {@code FONT_HEIGHT} stays 9 so vanilla layouts keep their rhythm.
 */
public final class UiFont extends FontRenderer {
   private static final int FIRST = 32;
   private static final int LAST = 255;
   private static final int PAD = 2;
   private static final int ATLAS_WIDTH = 512;
   private static final String EXTRA = "•…–—←→↑↓·";
   private static final int[] CODE_COLORS = new int[16];

   static {
      for (int i = 0; i < 16; i++) {
         int base = (i >> 3 & 1) * 85;
         int red = (i >> 2 & 1) * 170 + base;
         int green = (i >> 1 & 1) * 170 + base;
         int blue = (i & 1) * 170 + base;
         if (i == 6) {
            red += 85;
         }
         CODE_COLORS[i] = red << 16 | green << 8 | blue;
      }
   }

   private static final class Glyph {
      float advance;
      int x;
      int y;
      int width;
      int height;
   }

   private final Font baseFont;
   private final float size;
   private final Glyph[] glyphs = new Glyph[LAST + 1];
   private final Glyph[] extras = new Glyph[EXTRA.length()];
   private int builtScale = -1;
   private int texture = -1;
   private int atlasHeight;
   private float ascent;
   private float baselineOffset;

   UiFont(String resource, float size) {
      super(Minecraft.getMinecraft().gameSettings, new ResourceLocation("textures/font/ascii.png"), Minecraft.getMinecraft().getTextureManager(), false);
      this.baseFont = load(resource);
      this.size = size;
      // Center Inter's cap height on the 7-pixel cap box vanilla layouts are tuned for.
      this.baselineOffset = (7.0F + 0.727F * size) / 2.0F;
   }

   private static Font load(String resource) {
      try (InputStream stream = UiFont.class.getResourceAsStream(resource)) {
         if (stream != null) {
            return Font.createFont(Font.TRUETYPE_FONT, stream);
         }
      } catch (IOException | FontFormatException failure) {
         // Fall through to a system font; text stays readable even if the bundled font is missing.
      }
      return new Font("SansSerif", Font.PLAIN, 12);
   }

   private static int currentScale() {
      Minecraft minecraft = Minecraft.getMinecraft();
      return Math.max(1, new ScaledResolution(minecraft).getScaleFactor());
   }

   private void ensureBuilt() {
      int scale = currentScale();
      if (scale == this.builtScale && this.texture != -1) {
         return;
      }
      this.builtScale = scale;
      Font font = this.baseFont.deriveFont(this.size * scale);
      FontRenderContext context = new FontRenderContext(null, true, true);
      BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
      Graphics2D measure = probe.createGraphics();
      measure.setFont(font);
      java.awt.FontMetrics metrics = measure.getFontMetrics();
      this.ascent = metrics.getAscent();
      int rowHeight = metrics.getAscent() + metrics.getDescent() + PAD * 2;
      measure.dispose();

      int x = 0;
      int y = 0;
      for (int code = FIRST; code <= LAST + EXTRA.length(); code++) {
         char character = code <= LAST ? (char)code : EXTRA.charAt(code - LAST - 1);
         Glyph glyph = new Glyph();
         glyph.advance = font.canDisplay(character) ? (float)font.getStringBounds(String.valueOf(character), context).getWidth() : 0.0F;
         glyph.width = (int)Math.ceil(glyph.advance) + PAD * 2 + 2;
         glyph.height = rowHeight;
         if (x + glyph.width > ATLAS_WIDTH) {
            x = 0;
            y += rowHeight;
         }
         glyph.x = x;
         glyph.y = y;
         x += glyph.width;
         if (code <= LAST) {
            this.glyphs[code] = glyph;
         } else {
            this.extras[code - LAST - 1] = glyph;
         }
      }
      this.atlasHeight = Integer.highestOneBit(Math.max(1, y + rowHeight - 1)) << 1;

      BufferedImage atlas = new BufferedImage(ATLAS_WIDTH, this.atlasHeight, BufferedImage.TYPE_INT_ARGB);
      Graphics2D graphics = atlas.createGraphics();
      graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
      graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      graphics.setComposite(AlphaComposite.Src);
      graphics.setFont(font);
      graphics.setColor(Color.WHITE);
      for (int code = FIRST; code <= LAST + EXTRA.length(); code++) {
         char character = code <= LAST ? (char)code : EXTRA.charAt(code - LAST - 1);
         Glyph glyph = code <= LAST ? this.glyphs[code] : this.extras[code - LAST - 1];
         if (glyph.advance > 0.0F && !Character.isWhitespace(character)) {
            graphics.drawString(String.valueOf(character), glyph.x + PAD, glyph.y + PAD + this.ascent);
         }
      }
      graphics.dispose();
      Ui.whitenEdges(atlas);
      if (this.texture != -1) {
         TextureUtil.deleteTexture(this.texture);
      }
      this.texture = TextureUtil.glGenTextures();
      TextureUtil.uploadTextureImageAllocate(this.texture, atlas, true, true);
   }

   private Glyph glyph(char character) {
      if (character >= FIRST && character <= LAST) {
         return this.glyphs[character];
      }
      int extra = EXTRA.indexOf(character);
      return extra >= 0 ? this.extras[extra] : this.glyphs['?'];
   }

   /** Exact advance of a string in GUI units, skipping formatting codes. */
   public float width(String text) {
      if (text == null || text.isEmpty()) {
         return 0.0F;
      }
      this.ensureBuilt();
      float width = 0.0F;
      for (int i = 0; i < text.length(); i++) {
         char character = text.charAt(i);
         if (character == '§' && i + 1 < text.length()) {
            i++;
            continue;
         }
         width += this.glyph(character).advance;
      }
      return width / this.builtScale;
   }

   @Override
   public int getStringWidth(String text) {
      return (int)Math.ceil(this.width(text));
   }

   @Override
   public int getCharWidth(char character) {
      if (character == '§') {
         return -1;
      }
      this.ensureBuilt();
      return Math.round(this.glyph(character).advance / this.builtScale);
   }

   @Override
   public String trimStringToWidth(String text, int width, boolean reverse) {
      if (text == null || text.isEmpty()) {
         return "";
      }
      this.ensureBuilt();
      float limit = width * (float)this.builtScale;
      float used = 0.0F;
      StringBuilder builder = new StringBuilder();
      int start = reverse ? text.length() - 1 : 0;
      int step = reverse ? -1 : 1;
      for (int i = start; i >= 0 && i < text.length(); i += step) {
         char character = text.charAt(i);
         if (!reverse && character == '§' && i + 1 < text.length()) {
            builder.append(character).append(text.charAt(i + 1));
            i++;
            continue;
         }
         if (reverse && i > 0 && text.charAt(i - 1) == '§') {
            builder.insert(0, character).insert(0, '§');
            i--;
            continue;
         }
         float advance = this.glyph(character).advance;
         if (used + advance > limit) {
            break;
         }
         used += advance;
         if (reverse) {
            builder.insert(0, character);
         } else {
            builder.append(character);
         }
      }
      return builder.toString();
   }

   @Override
   public int drawString(String text, float x, float y, int color, boolean dropShadow) {
      if (text == null || text.isEmpty()) {
         return (int)x;
      }
      if ((color & 0xFC000000) == 0) {
         color |= 0xFF000000;
      }
      this.ensureBuilt();
      if (dropShadow) {
         int alpha = (color >>> 24) * 45 / 100;
         this.render(text, x + 0.5F, y + 0.5F, alpha << 24 | 0x05060A, true);
      }
      return (int)Math.ceil(this.render(text, x, y, color, false));
   }

   private float render(String text, float x, float y, int color, boolean shadow) {
      float scale = this.builtScale;
      // Snap the pen to the pixel grid so glyphs stay as sharp as they were rasterized.
      float penX = Math.round(x * scale);
      float baseline = Math.round((y + this.baselineOffset) * scale);
      float top = baseline - this.ascent - PAD;
      int alpha = color >>> 24;
      int current = color & 0xFFFFFF;

      GlStateManager.enableTexture2D();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.disableAlpha();
      GlStateManager.bindTexture(this.texture);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer buffer = tessellator.getWorldRenderer();
      setGlColor(current, alpha);
      buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
      for (int i = 0; i < text.length(); i++) {
         char character = text.charAt(i);
         if (character == '§' && i + 1 < text.length()) {
            int code = "0123456789abcdef".indexOf(Character.toLowerCase(text.charAt(i + 1)));
            int next = code >= 0 ? (shadow ? current : CODE_COLORS[code]) : Character.toLowerCase(text.charAt(i + 1)) == 'r' ? (shadow ? current : color & 0xFFFFFF) : current;
            if (next != current) {
               tessellator.draw();
               current = next;
               setGlColor(current, alpha);
               buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
            }
            i++;
            continue;
         }
         Glyph glyph = this.glyph(character);
         if (character != ' ') {
            float left = (penX - PAD) / scale;
            float right = left + glyph.width / scale;
            float upper = top / scale;
            float lower = upper + glyph.height / scale;
            float u0 = glyph.x / (float)ATLAS_WIDTH;
            float u1 = (glyph.x + glyph.width) / (float)ATLAS_WIDTH;
            float v0 = glyph.y / (float)this.atlasHeight;
            float v1 = (glyph.y + glyph.height) / (float)this.atlasHeight;
            buffer.pos(left, lower, 0.0D).tex(u0, v1).endVertex();
            buffer.pos(right, lower, 0.0D).tex(u1, v1).endVertex();
            buffer.pos(right, upper, 0.0D).tex(u1, v0).endVertex();
            buffer.pos(left, upper, 0.0D).tex(u0, v0).endVertex();
         }
         penX += glyph.advance;
      }
      tessellator.draw();
      GlStateManager.enableAlpha();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      return penX / scale;
   }

   private static void setGlColor(int rgb, int alpha) {
      GlStateManager.color((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F, alpha / 255.0F);
   }
}
