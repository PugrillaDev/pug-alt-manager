package dev.pugrilla.altmanager.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * The Pugrilla look for every screen: the client's palette, anti-aliased rounded panels and controls, Inter text,
 * line icons and the pug brand mark. All coordinates are GUI units; shapes are rasterized at the GUI scale.
 */
public final class Ui {
   // Palette shared with the Pugrilla click GUI (client.clickgui.render.GuiTheme / GuiRenderer).
   public static final int CANVAS_TOP = 0xFF0E1017;
   public static final int CANVAS_BOTTOM = 0xFF12141D;
   public static final int PANEL = 0xFF181B22;
   public static final int HEADER = 0xFF1C2029;
   public static final int INSET = 0xFF12151C;
   public static final int CONTROL = 0xFF1F232D;
   public static final int HOVER = 0xFF252A36;
   public static final int SELECTED = 0xFF29273C;
   public static final int BORDER = 0xFF2C323E;
   public static final int BORDER_SOFT = 0xFF22262F;
   public static final int TEXT = 0xFFE8EAF0;
   public static final int MUTED = 0xFFA6ADBD;
   public static final int DIM = 0xFF7F899B;
   public static final int ACCENT = 0xFFB7A4F4;
   public static final int ACCENT_HOVER = 0xFFC9BBF8;
   public static final int ACCENT_DIM = 0xA58872F6;
   public static final int TEXT_DARK = 0xFF111019;
   public static final int SUCCESS = 0xFF8FD9A8;
   public static final int WARNING = 0xFFF2CD7E;
   public static final int DANGER = 0xFFF08A8A;
   public static final int INFO = 0xFF8DB4F2;

   public enum Icon {
      SEARCH, PLAY, PAUSE, CAPE, PLUS, CHEVRON_DOWN, CHEVRON_RIGHT, CLOSE, LOCK, UNLOCK, USER, FOLDER, CARD, SLIDERS, CHECK, ARROW_RIGHT, SORT, LOGIN, TRASH, MOVE, GLOBE
   }

   private static UiFont regular;
   private static UiFont semibold;
   private static int fillMask = -1;
   private static int outlineMask = -1;
   private static final Map<String, Integer> ICONS = new HashMap<>();
   private static final Map<Integer, Integer> BRAND = new HashMap<>();
   private static BufferedImage brandSource;
   private static boolean brandMissing;

   private Ui() {
   }

   // ---------------------------------------------------------------- text

   public static UiFont font() {
      if (regular == null) {
         regular = new UiFont("/assets/pugaltmanager/fonts/Inter-Regular.ttf", 8.5F);
      }
      return regular;
   }

   public static UiFont bold() {
      if (semibold == null) {
         semibold = new UiFont("/assets/pugaltmanager/fonts/Inter-Semibold.ttf", 8.5F);
      }
      return semibold;
   }

   public static float width(String text) {
      return font().width(text);
   }

   public static void text(String text, float x, float y, int color) {
      font().drawString(text, x, y, color, false);
   }

   public static void textBold(String text, float x, float y, int color) {
      bold().drawString(text, x, y, color, false);
   }

   public static void textCentered(String text, float centerX, float y, int color) {
      text(text, centerX - width(text) / 2.0F, y, color);
   }

   public static void textRight(String text, float right, float y, int color) {
      text(text, right - width(text), y, color);
   }

   /** Shortens text with an ellipsis so it fits the given width. */
   public static String fit(String text, float maxWidth) {
      return fit(font(), text, maxWidth);
   }

   public static String fit(UiFont font, String text, float maxWidth) {
      if (text == null || maxWidth <= 0.0F) {
         return "";
      }
      if (font.width(text) <= maxWidth) {
         return text;
      }
      String ellipsis = "…";
      float available = maxWidth - font.width(ellipsis);
      int low = 0;
      int high = text.length();
      while (low < high) {
         int middle = (low + high + 1) >>> 1;
         if (font.width(text.substring(0, middle)) <= available) {
            low = middle;
         } else {
            high = middle - 1;
         }
      }
      return low == 0 ? "" : text.substring(0, low) + ellipsis;
   }

   // ---------------------------------------------------------------- flat shapes

   public static void rect(float left, float top, float right, float bottom, int color) {
      if (right <= left || bottom <= top || (color >>> 24) == 0) {
         return;
      }
      gradient(left, top, right, bottom, color, color);
   }

   public static void gradient(float left, float top, float right, float bottom, int topColor, int bottomColor) {
      GlStateManager.disableTexture2D();
      GlStateManager.enableBlend();
      GlStateManager.disableAlpha();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.shadeModel(GL11.GL_SMOOTH);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer buffer = tessellator.getWorldRenderer();
      buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
      color(buffer.pos(left, bottom, 0.0D), bottomColor);
      color(buffer.pos(right, bottom, 0.0D), bottomColor);
      color(buffer.pos(right, top, 0.0D), topColor);
      color(buffer.pos(left, top, 0.0D), topColor);
      tessellator.draw();
      GlStateManager.shadeModel(GL11.GL_FLAT);
      GlStateManager.enableAlpha();
      GlStateManager.enableTexture2D();
   }

   private static void color(WorldRenderer vertex, int color) {
      vertex.color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
   }

   // ---------------------------------------------------------------- rounded shapes

   public static void rounded(float left, float top, float right, float bottom, float radius, int color) {
      rounded(left, top, right, bottom, radius, color, 15);
   }

   /** Corner bits: top-left 1, top-right 2, bottom-right 4, bottom-left 8. */
   public static void rounded(float left, float top, float right, float bottom, float radius, int color, int corners) {
      if (right <= left || bottom <= top || (color >>> 24) == 0) {
         return;
      }
      if (fillMask == -1) {
         fillMask = uploadMask(false);
      }
      nineSlice(fillMask, left, top, right, bottom, radius, color, corners);
   }

   /** Hollow rounded outline; the stroke is a quarter of the radius, so radius 4 gives a one-unit line. */
   public static void outline(float left, float top, float right, float bottom, float radius, int color) {
      if (right <= left || bottom <= top || (color >>> 24) == 0) {
         return;
      }
      if (outlineMask == -1) {
         outlineMask = uploadMask(true);
      }
      nineSlice(outlineMask, left, top, right, bottom, radius, color, 15);
   }

   private static int uploadMask(boolean hollow) {
      int size = 64;
      BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
      Graphics2D graphics = image.createGraphics();
      graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      graphics.setColor(Color.WHITE);
      graphics.fillRoundRect(0, 0, size, size, 32, 32);
      if (hollow) {
         graphics.setComposite(AlphaComposite.Clear);
         graphics.fillRoundRect(4, 4, size - 8, size - 8, 24, 24);
      }
      graphics.dispose();
      whitenEdges(image);
      int texture = TextureUtil.glGenTextures();
      TextureUtil.uploadTextureImageAllocate(texture, image, true, true);
      return texture;
   }

   /** Gives every pixel a white color channel so linear filtering never darkens anti-aliased edges. */
   static void whitenEdges(BufferedImage image) {
      int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
      for (int i = 0; i < pixels.length; i++) {
         pixels[i] = pixels[i] & 0xFF000000 | 0xFFFFFF;
      }
      image.setRGB(0, 0, image.getWidth(), image.getHeight(), pixels, 0, image.getWidth());
   }

   private static void nineSlice(int texture, float left, float top, float right, float bottom, float radius, int color, int corners) {
      float r = Math.max(0.0F, Math.min(radius, Math.min(right - left, bottom - top) / 2.0F));
      beginTextured(texture, color);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer buffer = tessellator.getWorldRenderer();
      buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
      for (int row = 0; row < 3; row++) {
         for (int column = 0; column < 3; column++) {
            float x0 = column == 0 ? left : column == 1 ? left + r : right - r;
            float x1 = column == 0 ? left + r : column == 1 ? right - r : right;
            float y0 = row == 0 ? top : row == 1 ? top + r : bottom - r;
            float y1 = row == 0 ? top + r : row == 1 ? bottom - r : bottom;
            float u0 = column == 0 ? 0.0F : column == 1 ? 0.25F : 0.75F;
            float u1 = column == 0 ? 0.25F : column == 1 ? 0.75F : 1.0F;
            float v0 = row == 0 ? 0.0F : row == 1 ? 0.25F : 0.75F;
            float v1 = row == 0 ? 0.25F : row == 1 ? 0.75F : 1.0F;
            int corner = row == 0 ? (column == 0 ? 1 : column == 2 ? 2 : 0) : row == 2 ? (column == 0 ? 8 : column == 2 ? 4 : 0) : 0;
            if (corner != 0 && (corners & corner) == 0) {
               u0 = u1 = v0 = v1 = 0.5F;
            }
            if (x1 <= x0 || y1 <= y0) {
               continue;
            }
            buffer.pos(x0, y1, 0.0D).tex(u0, v1).endVertex();
            buffer.pos(x1, y1, 0.0D).tex(u1, v1).endVertex();
            buffer.pos(x1, y0, 0.0D).tex(u1, v0).endVertex();
            buffer.pos(x0, y0, 0.0D).tex(u0, v0).endVertex();
         }
      }
      tessellator.draw();
      endTextured();
   }

   private static void beginTextured(int texture, int color) {
      GlStateManager.enableTexture2D();
      GlStateManager.enableBlend();
      GlStateManager.disableAlpha();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.bindTexture(texture);
      GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, (color >>> 24) / 255.0F);
   }

   private static void endTextured() {
      GlStateManager.enableAlpha();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static void quad(int texture, float left, float top, float right, float bottom, int color) {
      beginTextured(texture, color);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer buffer = tessellator.getWorldRenderer();
      buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
      buffer.pos(left, bottom, 0.0D).tex(0.0D, 1.0D).endVertex();
      buffer.pos(right, bottom, 0.0D).tex(1.0D, 1.0D).endVertex();
      buffer.pos(right, top, 0.0D).tex(1.0D, 0.0D).endVertex();
      buffer.pos(left, top, 0.0D).tex(0.0D, 0.0D).endVertex();
      tessellator.draw();
      endTextured();
   }

   // ---------------------------------------------------------------- composite pieces

   /** A Pugrilla panel: rounded body, a soft edge, and optionally a header strip with icon, title and count. */
   public static void panel(float left, float top, float right, float bottom) {
      rounded(left - 1, top - 1, right + 1, bottom + 1, 6, 0x40000000);
      rounded(left, top, right, bottom, 5, PANEL);
      outline(left, top, right, bottom, 4, 0x14FFFFFF);
   }

   public static final int PANEL_HEADER = 24;

   public static void panelHeader(float left, float top, float right, Icon icon, String title, String count) {
      float x = left + 10;
      if (icon != null) {
         icon(icon, x, top + 7, 10, ACCENT);
         x += 16;
      }
      textBold(fit(bold(), title, right - x - 30), x, top + 8, TEXT);
      if (count != null) {
         textRight(count, right - 10, top + 8, DIM);
      }
   }

   /** Row highlight: hover and selection fills plus the small lavender pill Pugrilla uses for enabled modules. */
   public static void row(float left, float top, float right, float bottom, boolean hovered, boolean selected, boolean marked) {
      if (selected) {
         rounded(left, top, right, bottom, 4, SELECTED);
      } else if (hovered) {
         rounded(left, top, right, bottom, 4, HOVER);
      }
      if (marked) {
         float middle = (top + bottom) / 2.0F;
         rounded(left + 3, middle - 4, left + 5, middle + 4, 1, ACCENT);
      }
   }

   /** Keycap-style chip such as RSHIFT in the click GUI; returns its width. */
   public static float chip(String label, float right, float top, int color, boolean filled) {
      float width = width(label) + 8;
      float left = right - width;
      if (filled) {
         rounded(left, top, right, top + 11, 3, color & 0x00FFFFFF | 0x2E000000);
      }
      outline(left, top, right, top + 11, 3, color & 0x00FFFFFF | 0x70000000);
      text(label, left + 4, top + 1.5F, color);
      return width;
   }

   public static void divider(float x, float top, float bottom) {
      rect(x, top, x + 1, bottom, BORDER);
   }

   public static void separator(float left, float right, float y) {
      rect(left, y, right, y + 1, BORDER_SOFT);
   }

   /** The screen canvas: a deep navy wash over the title screen, or a dimmed world while in game. */
   public static void background(GuiScreen screen) {
      if (Minecraft.getMinecraft().theWorld != null) {
         gradient(0, 0, screen.width, screen.height, 0xB80C0E15, 0xD00C0E15);
      } else {
         gradient(0, 0, screen.width, screen.height, CANVAS_TOP, CANVAS_BOTTOM);
      }
      gradient(0, 0, screen.width, Math.min(screen.height, 140), 0x14B7A4F4, 0x00B7A4F4);
   }

   /** Standard title block for secondary screens: brand mark, title and a muted subtitle, left aligned in a top bar. */
   public static void header(GuiScreen screen, String title, String subtitle) {
      rect(0, 0, screen.width, 30, 0x66101219);
      rect(0, 30, screen.width, 31, BORDER_SOFT);
      brand(10, 6, 18);
      float x = 34;
      textBold(title, x, 7, TEXT);
      if (subtitle != null && !subtitle.isEmpty()) {
         text(fit(subtitle, screen.width - x - 12), x, 18, DIM);
      }
   }

   // ---------------------------------------------------------------- text fields

   public static void field(GuiTextField field, String placeholder) {
      field(field, placeholder, false);
   }

   /**
    * Draws a text field as an inset rounded control. The vanilla box is switched off for the duration of the draw
    * and the field is shifted into the padding, so its own text, cursor and selection rendering are kept.
    */
   public static void field(GuiTextField field, String placeholder, boolean password) {
      if (!field.getVisible()) {
         return;
      }
      int x = field.xPosition;
      int y = field.yPosition;
      int width = field.width;
      int height = field.height;
      boolean focused = field.isFocused();
      rounded(x, y, x + width, y + height, 4, INSET);
      outline(x, y, x + width, y + height, 4, focused ? ACCENT_DIM : BORDER);
      fieldContent(field, password);
      if (field.getText().isEmpty() && !focused && placeholder != null) {
         text(fit(placeholder, width - 12), x + 6, y + (height - 8) / 2.0F, DIM);
      }
   }

   /** Draws only the field's text, cursor and selection, inset six units into its bounds. */
   public static void fieldContent(GuiTextField field, boolean password) {
      int x = field.xPosition;
      int y = field.yPosition;
      int width = field.width;
      boolean background = field.getEnableBackgroundDrawing();
      field.setEnableBackgroundDrawing(false);
      field.xPosition = x + 6;
      field.yPosition = y + (field.height - 8) / 2;
      field.width = width - 12;
      field.setTextColor(TEXT);
      try {
         if (password && !field.getText().isEmpty()) {
            drawMasked(field);
         } else {
            field.drawTextBox();
         }
      } finally {
         field.xPosition = x;
         field.yPosition = y;
         field.width = width;
         field.setEnableBackgroundDrawing(background);
      }
   }

   private static void drawMasked(GuiTextField field) {
      String secret = field.getText();
      int cursor = field.getCursorPosition();
      int selection = field.getSelectionEnd();
      char[] mask = new char[secret.length()];
      Arrays.fill(mask, '•');
      try {
         field.setText(new String(mask));
         field.setCursorPosition(cursor);
         field.setSelectionPos(selection);
         field.drawTextBox();
      } finally {
         field.setText(secret);
         field.setCursorPosition(cursor);
         field.setSelectionPos(selection);
      }
   }

   // ---------------------------------------------------------------- scrolling

   public static void scissor(float left, float top, float right, float bottom) {
      Minecraft minecraft = Minecraft.getMinecraft();
      int scale = new ScaledResolution(minecraft).getScaleFactor();
      int x = (int)Math.floor(left * scale);
      int y = (int)Math.floor(minecraft.displayHeight - bottom * scale);
      GL11.glEnable(GL11.GL_SCISSOR_TEST);
      GL11.glScissor(x, Math.max(0, y), Math.max(0, (int)Math.ceil((right - left) * scale)), Math.max(0, (int)Math.ceil((bottom - top) * scale)));
   }

   public static void endScissor() {
      GL11.glDisable(GL11.GL_SCISSOR_TEST);
   }

   /** Thin rounded scrollbar; nothing is drawn when everything fits. */
   public static void scrollbar(float x, float top, float bottom, int contentHeight, int scrolled, int maxScroll, boolean active) {
      if (maxScroll <= 0 || contentHeight <= 0) {
         return;
      }
      float view = bottom - top;
      float thumb = Math.max(20.0F, Math.min(view - 4, view * view / contentHeight));
      float thumbTop = top + (view - thumb) * Math.max(0, Math.min(scrolled, maxScroll)) / maxScroll;
      rounded(x, top, x + 3, bottom, 1.5F, 0x10FFFFFF);
      rounded(x, thumbTop, x + 3, thumbTop + thumb, 1.5F, active ? ACCENT : 0x50FFFFFF);
   }

   // ---------------------------------------------------------------- tooltips

   /** Wrapped single-paragraph tooltip for a screen. */
   public static void tooltip(GuiScreen screen, String text, int mouseX, int mouseY) {
      tooltip(font().listFormattedStringToWidth(text, Math.min(240, screen.width / 2)), mouseX, mouseY, screen.width, screen.height);
   }

   public static void tooltip(List<String> lines, int mouseX, int mouseY, int screenWidth, int screenHeight) {
      if (lines == null || lines.isEmpty()) {
         return;
      }
      float width = 0;
      for (String line : lines) {
         width = Math.max(width, width(line));
      }
      float height = lines.size() * 10 + 6;
      float left = mouseX + 10;
      float top = mouseY - 4;
      if (left + width + 12 > screenWidth - 4) {
         left = mouseX - width - 22;
      }
      top = Math.max(4, Math.min(top, screenHeight - height - 4));
      GlStateManager.pushMatrix();
      GlStateManager.translate(0, 0, 400);
      rounded(left - 1, top - 1, left + width + 13, top + height + 1, 5, 0x60000000);
      rounded(left, top, left + width + 12, top + height, 4, HEADER);
      outline(left, top, left + width + 12, top + height, 4, BORDER);
      float y = top + 4;
      for (String line : lines) {
         text(line, left + 6, y, TEXT);
         y += 10;
      }
      GlStateManager.popMatrix();
   }

   // ---------------------------------------------------------------- brand mark

   /** The Pugrilla pug, downsampled once per pixel size so it stays smooth at any GUI scale. */
   public static void brand(float x, float y, float size) {
      int scale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
      int pixels = Math.max(8, Math.round(size * scale));
      Integer texture = BRAND.get(pixels);
      if (texture == null) {
         BufferedImage source = brandSource();
         if (source == null) {
            return;
         }
         BufferedImage scaled = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
         Graphics2D graphics = scaled.createGraphics();
         graphics.drawImage(source.getScaledInstance(pixels, pixels, Image.SCALE_AREA_AVERAGING), 0, 0, null);
         graphics.dispose();
         texture = TextureUtil.glGenTextures();
         TextureUtil.uploadTextureImageAllocate(texture, scaled, true, true);
         BRAND.put(pixels, texture);
      }
      quad(texture, x, y, x + size, y + size, 0xFFFFFFFF);
   }

   private static BufferedImage brandSource() {
      if (brandSource == null && !brandMissing) {
         try (InputStream stream = Ui.class.getResourceAsStream("/assets/pugaltmanager/textures/pugrilla.png")) {
            brandSource = stream == null ? null : ImageIO.read(stream);
         } catch (Exception failure) {
            brandSource = null;
         }
         brandMissing = brandSource == null;
      }
      return brandSource;
   }

   // ---------------------------------------------------------------- icons

   /** Line icons in the click GUI's style, drawn on a 16-unit grid and cached per pixel size. */
   public static void icon(Icon icon, float x, float y, float size, int color) {
      int scale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
      int pixels = Math.max(6, Math.round(size * scale));
      String key = icon.name() + ':' + pixels;
      Integer texture = ICONS.get(key);
      if (texture == null) {
         BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
         Graphics2D graphics = image.createGraphics();
         graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         graphics.scale(pixels / 16.0, pixels / 16.0);
         graphics.setColor(Color.WHITE);
         graphics.setStroke(new BasicStroke(1.6F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         paintIcon(graphics, icon);
         graphics.dispose();
         whitenEdges(image);
         texture = TextureUtil.glGenTextures();
         TextureUtil.uploadTextureImageAllocate(texture, image, true, true);
         ICONS.put(key, texture);
      }
      quad(texture, x, y, x + size, y + size, color);
   }

   private static void paintIcon(Graphics2D g, Icon icon) {
      switch (icon) {
         case SEARCH:
            g.draw(new Ellipse2D.Float(2.5F, 2.5F, 8.5F, 8.5F));
            g.draw(new Line2D.Float(10.2F, 10.2F, 13.5F, 13.5F));
            break;
         case PLAY:
            g.fill(path(4.5F, 3, 13, 8, 4.5F, 13, 4.5F, 3));
            break;
         case PAUSE:
            g.fill(new RoundRectangle2D.Float(4, 3, 3, 10, 1.5F, 1.5F));
            g.fill(new RoundRectangle2D.Float(9, 3, 3, 10, 1.5F, 1.5F));
            break;
         case CAPE:
            g.draw(path(4, 2.5F, 12, 2.5F, 13.5F, 13.5F, 8, 11.5F, 2.5F, 13.5F, 4, 2.5F));
            break;
         case PLUS:
            g.draw(new Line2D.Float(8, 3, 8, 13));
            g.draw(new Line2D.Float(3, 8, 13, 8));
            break;
         case CHEVRON_DOWN:
            g.draw(path(4, 6, 8, 10, 12, 6));
            break;
         case CHEVRON_RIGHT:
            g.draw(path(6, 4, 10, 8, 6, 12));
            break;
         case CLOSE:
            g.draw(new Line2D.Float(4, 4, 12, 12));
            g.draw(new Line2D.Float(12, 4, 4, 12));
            break;
         case LOCK:
            g.draw(new RoundRectangle2D.Float(3, 7, 10, 7, 2.5F, 2.5F));
            g.draw(new Arc2D.Float(5, 2.5F, 6, 8, 0, 180, Arc2D.OPEN));
            g.draw(new Line2D.Float(5, 6.5F, 5, 7));
            g.draw(new Line2D.Float(11, 6.5F, 11, 7));
            break;
         case UNLOCK:
            g.draw(new RoundRectangle2D.Float(3, 7, 10, 7, 2.5F, 2.5F));
            g.draw(new Arc2D.Float(5, 1.5F, 6, 8, 20, 160, Arc2D.OPEN));
            g.draw(new Line2D.Float(5, 5.5F, 5, 7));
            break;
         case GLOBE:
            g.draw(new Ellipse2D.Float(2, 2, 12, 12));
            g.draw(new Ellipse2D.Float(5.5F, 2, 5, 12));
            g.draw(new Line2D.Float(2, 8, 14, 8));
            break;
         case USER:
            g.draw(new Ellipse2D.Float(5, 2, 6, 6));
            g.draw(new Arc2D.Float(2.5F, 9, 11, 9, 0, 180, Arc2D.OPEN));
            break;
         case FOLDER:
            g.draw(path(2, 4, 6, 4, 7.5F, 5.5F, 14, 5.5F, 14, 13, 2, 13, 2, 4));
            break;
         case CARD:
            g.draw(new RoundRectangle2D.Float(2, 3.5F, 12, 9, 2.5F, 2.5F));
            g.draw(new Ellipse2D.Float(4.2F, 5.8F, 3, 3));
            g.draw(new Line2D.Float(9, 6.5F, 12, 6.5F));
            g.draw(new Line2D.Float(9, 9.5F, 11, 9.5F));
            break;
         case SLIDERS:
            g.draw(new Line2D.Float(2.5F, 5, 13.5F, 5));
            g.draw(new Line2D.Float(2.5F, 11, 13.5F, 11));
            g.fill(new Ellipse2D.Float(4, 3, 4, 4));
            g.fill(new Ellipse2D.Float(8.5F, 9, 4, 4));
            break;
         case CHECK:
            g.draw(path(3, 8.5F, 6.5F, 12, 13, 4.5F));
            break;
         case ARROW_RIGHT:
            g.draw(new Line2D.Float(3, 8, 13, 8));
            g.draw(path(9, 4, 13, 8, 9, 12));
            break;
         case SORT:
            g.draw(new Line2D.Float(5, 3, 5, 13));
            g.draw(path(2.5F, 5.5F, 5, 3, 7.5F, 5.5F));
            g.draw(new Line2D.Float(11, 3, 11, 13));
            g.draw(path(8.5F, 10.5F, 11, 13, 13.5F, 10.5F));
            break;
         case LOGIN:
            g.draw(path(9, 2.5F, 13.5F, 2.5F, 13.5F, 13.5F, 9, 13.5F));
            g.draw(new Line2D.Float(2.5F, 8, 10, 8));
            g.draw(path(7, 5, 10, 8, 7, 11));
            break;
         case TRASH:
            g.draw(new Line2D.Float(2.5F, 4.5F, 13.5F, 4.5F));
            g.draw(path(6, 4.5F, 6.5F, 2.5F, 9.5F, 2.5F, 10, 4.5F));
            g.draw(path(4, 4.5F, 5, 13.5F, 11, 13.5F, 12, 4.5F));
            break;
         case MOVE:
            g.draw(path(2, 4, 6, 4, 7.5F, 5.5F, 14, 5.5F, 14, 13, 2, 13, 2, 4));
            g.draw(new Line2D.Float(5.5F, 9.5F, 10.5F, 9.5F));
            g.draw(path(8.5F, 7.5F, 10.5F, 9.5F, 8.5F, 11.5F));
            break;
         default:
            break;
      }
   }

   private static Path2D.Float path(float... points) {
      Path2D.Float path = new Path2D.Float();
      path.moveTo(points[0], points[1]);
      for (int i = 2; i + 1 < points.length; i += 2) {
         path.lineTo(points[i], points[i + 1]);
      }
      return path;
   }
}
