package dev.pugrilla.altmanager.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One cape a Minecraft profile owns, as listed by the profile endpoint. Only the active cape shows in game. */
public final class ProfileCape {
   private final String id;
   private final String alias;
   private final String url;
   private final boolean active;

   public ProfileCape(String id, String alias, String url, boolean active) {
      this.id = id;
      this.alias = alias;
      this.url = url;
      this.active = active;
   }

   public String getId() { return this.id; }
   /** Mojang's display name for the cape, such as "Migrator" or "15th Anniversary". */
   public String getAlias() { return this.alias; }
   public String getUrl() { return this.url; }
   public boolean isActive() { return this.active; }

   public ProfileCape withActive(boolean active) {
      return new ProfileCape(this.id, this.alias, this.url, active);
   }

   /** Reads the {@code capes} array of a profile response; capes with untrusted texture hosts are skipped. */
   public static List<ProfileCape> parse(String profileJson) {
      try {
         JsonObject profile = new JsonParser().parse(profileJson).getAsJsonObject();
         if (!profile.has("capes") || !profile.get("capes").isJsonArray()) {
            return Collections.emptyList();
         }
         JsonArray array = profile.getAsJsonArray("capes");
         List<ProfileCape> capes = new ArrayList<>(array.size());
         for (JsonElement element : array) {
            if (!element.isJsonObject()) {
               continue;
            }
            JsonObject cape = element.getAsJsonObject();
            String id = string(cape, "id");
            String url = string(cape, "url");
            if (id == null || url == null || !SkinProfileCache.isTrustedTexture(url)) {
               continue;
            }
            String alias = string(cape, "alias");
            boolean active = "ACTIVE".equalsIgnoreCase(string(cape, "state"));
            capes.add(new ProfileCape(id, alias == null || alias.isEmpty() ? "Cape" : alias, url, active));
         }
         return Collections.unmodifiableList(capes);
      } catch (RuntimeException malformed) {
         return Collections.emptyList();
      }
   }

   private static String string(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value == null || value.isJsonNull() || !value.isJsonPrimitive() ? null : value.getAsString();
   }
}
