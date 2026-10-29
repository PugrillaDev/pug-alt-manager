package dev.pugrilla.altmanager.skin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** UUID-to-texture metadata (skin, model and cape). Minecraft's SkinManager caches the PNG data by hash. */
public final class SkinProfileCache {
   /** Bumped when an entry starts holding more data; older entries are refreshed on first use. */
   private static final int FORMAT_VERSION = 2;
   private final Path directory;

   public SkinProfileCache(Path directory) {
      this.directory = directory;
   }

   public MinecraftProfileTexture read(UUID uuid) {
      JsonObject data = this.readJson(uuid);
      if (data == null || !data.has("url")) {
         return null;
      }
      try {
         String url = data.get("url").getAsString();
         if (!isTrustedTexture(url)) {
            return null;
         }
         Map<String, String> metadata = Collections.emptyMap();
         if (data.has("model") && "slim".equals(data.get("model").getAsString())) {
            metadata = new HashMap<>();
            metadata.put("model", "slim");
         }
         return new MinecraftProfileTexture(url, metadata);
      } catch (RuntimeException ignored) {
         return null;
      }
   }

   /** The cached Mojang cape, or null when the profile has none or nothing is cached. */
   public MinecraftProfileTexture readCape(UUID uuid) {
      JsonObject data = this.readJson(uuid);
      if (data == null || !data.has("cape")) {
         return null;
      }
      try {
         String url = data.get("cape").getAsString();
         return isTrustedTexture(url) ? new MinecraftProfileTexture(url, Collections.emptyMap()) : null;
      } catch (RuntimeException ignored) {
         return null;
      }
   }

   private JsonObject readJson(UUID uuid) {
      try {
         Path path = this.directory.resolve(uuid + ".json");
         if (Files.size(path) > 8192L) {
            return null;
         }
         return new JsonParser().parse(new String(Files.readAllBytes(path), StandardCharsets.UTF_8)).getAsJsonObject();
      } catch (IOException | RuntimeException ignored) {
         return null;
      }
   }

   /** True while the entry is less than a day old and was written by a version that also records the cape. */
   public boolean isFresh(UUID uuid, long now) {
      try {
         JsonObject data = this.readJson(uuid);
         if (data == null || !data.has("v") || data.get("v").getAsInt() != FORMAT_VERSION) {
            return false;
         }
         long modified = Files.getLastModifiedTime(this.directory.resolve(uuid + ".json")).toMillis();
         return now >= modified && now - modified < 86400000L;
      } catch (IOException ignored) {
         return false;
      }
   }

   public void write(UUID uuid, MinecraftProfileTexture texture) throws IOException {
      this.write(uuid, texture, null);
   }

   public void write(UUID uuid, MinecraftProfileTexture skin, MinecraftProfileTexture cape) throws IOException {
      if (!isTrustedTexture(skin.getUrl())) {
         throw new IOException("Untrusted player skin host");
      }
      Files.createDirectories(this.directory);
      JsonObject data = new JsonObject();
      data.addProperty("v", FORMAT_VERSION);
      data.addProperty("url", skin.getUrl());
      String model = skin.getMetadata("model");
      if (model != null) {
         data.addProperty("model", model);
      }
      if (cape != null && isTrustedTexture(cape.getUrl())) {
         data.addProperty("cape", cape.getUrl());
      }
      Path temporary = Files.createTempFile(this.directory, "skin-", ".tmp");
      try {
         Files.write(temporary, data.toString().getBytes(StandardCharsets.UTF_8));
         Files.move(temporary, this.directory.resolve(uuid + ".json"), StandardCopyOption.REPLACE_EXISTING);
      } finally {
         Files.deleteIfExists(temporary);
      }
   }

   public void invalidate(UUID uuid) throws IOException {
      Files.deleteIfExists(this.directory.resolve(uuid + ".json"));
   }

   public static boolean isTrustedTexture(String url) {
      try {
         URI uri = URI.create(url);
         return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
            && "textures.minecraft.net".equalsIgnoreCase(uri.getHost()) && uri.getUserInfo() == null
            && uri.getPort() == -1 && uri.getPath().startsWith("/texture/");
      } catch (RuntimeException ignored) {
         return false;
      }
   }
}
