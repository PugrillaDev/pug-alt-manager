package dev.pugrilla.altmanager.skin;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.util.AltManagerUtils;

import com.mojang.authlib.exceptions.AuthenticationException;
import java.awt.image.BufferedImage;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IImageBuffer;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.util.ResourceLocation;

/** OptiFine cape lookups and the cape editor hand-off, mirroring what OptiFine itself does in game. */
public final class CapeService {
   private static final String OPTIFINE_CAPE_URL = "http://s.optifine.net/capes/";
   private static final String OPTIFINE_EDITOR_URL = "https://optifine.net/capeChange?u=";
   private static final long RETRY_DELAY_MS = 600000L;
   private final AltManager manager;
   private final Map<String, OptifineCape> optifineCapes = new ConcurrentHashMap<>();

   /** A downloaded OptiFine cape. Textures are padded to a 64x32 multiple, like OptiFine's CapeImageBuffer. */
   public static final class OptifineCape implements IImageBuffer {
      private final ResourceLocation location;
      private volatile int textureWidth = 64;
      private volatile int textureHeight = 32;
      private volatile boolean available;
      private volatile long requestedAt;

      private OptifineCape(ResourceLocation location) {
         this.location = location;
      }

      public ResourceLocation getLocation() { return this.location; }
      public int getTextureWidth() { return this.textureWidth; }
      public int getTextureHeight() { return this.textureHeight; }
      public boolean isAvailable() { return this.available; }

      @Override
      public BufferedImage parseUserSkin(BufferedImage image) {
         int width = 64;
         int height = 32;
         while (width < image.getWidth() || height < image.getHeight()) {
            width *= 2;
            height *= 2;
         }
         BufferedImage padded = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
         padded.getGraphics().drawImage(image, 0, 0, null);
         this.textureWidth = width;
         this.textureHeight = height;
         return padded;
      }

      @Override
      public void skinAvailable() {
         this.available = true;
      }
   }

   public CapeService(AltManager manager) {
      this.manager = manager;
   }

   /** Starts (or reuses) the download of a player's OptiFine cape; call from the client thread. */
   public OptifineCape getOptifineCape(String username) {
      if (username == null || !AltManagerUtils.MINECRAFT_USERNAME_PATTERN.matcher(username).matches()) {
         return null;
      }
      String key = username.toLowerCase(Locale.ROOT);
      OptifineCape cape = this.optifineCapes.get(key);
      long now = System.currentTimeMillis();
      if (cape == null || (!cape.available && now - cape.requestedAt > RETRY_DELAY_MS)) {
         ResourceLocation location = new ResourceLocation(AltManager.MOD_ID, "capes/optifine/" + key + "/" + now);
         cape = new OptifineCape(location);
         cape.requestedAt = now;
         Minecraft.getMinecraft().getTextureManager().loadTexture(location, new ThreadDownloadImageData(null, OPTIFINE_CAPE_URL + username + ".png", null, cape));
         this.optifineCapes.put(key, cape);
      }
      return cape;
   }

   public void forgetOptifineCape(String username) {
      if (username != null) {
         this.optifineCapes.remove(username.toLowerCase(Locale.ROOT));
      }
   }

   /**
    * Authenticates the account against Mojang's session server with a one-time server id and returns the OptiFine
    * cape editor link bound to it. Runs network calls, so call it off the client thread.
    */
   public String createOptifineEditorLink(AbstractAccount account) throws AuthenticationException {
      SecureRandom random = new SecureRandom();
      String serverId = new BigInteger(128, random).xor(new BigInteger(128, new SecureRandom())).toString(16);
      Minecraft.getMinecraft().getSessionService().joinServer(account.createSessionObject().getProfile(), account.getAccessToken(), serverId);
      return OPTIFINE_EDITOR_URL + account.getUuid().toString().replace("-", "") + "&n=" + account.getUsername() + "&s=" + serverId;
   }

   public AltManager getManager() {
      return this.manager;
   }
}
