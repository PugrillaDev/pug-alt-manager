package dev.pugrilla.altmanager.lunar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The account's own Lunar Client locker, as returned by the LunarWebsocket REST project
 * ({@code GET /user/{uuid}/profile}): rank, every owned cosmetic and emote, the equipped set, and outfits.
 */
public final class LunarLocker {
   public static final class Cosmetic {
      private final int id;
      private final String name;
      private final long expiresAt;

      Cosmetic(int id, String name, long expiresAt) {
         this.id = id;
         this.name = name;
         this.expiresAt = expiresAt;
      }

      public int getId() { return this.id; }
      /** Catalog name, falling back to the bundled catalog and then to "Cosmetic #id". */
      public String getName() { return this.name; }
      /** Epoch millis when a temporary cosmetic expires, or 0 for permanent ones. */
      public long getExpiresAt() { return this.expiresAt; }
   }

   public static final class Outfit {
      private final String name;
      private final boolean favorite;
      private final int cosmeticCount;

      Outfit(String name, boolean favorite, int cosmeticCount) {
         this.name = name;
         this.favorite = favorite;
         this.cosmeticCount = cosmeticCount;
      }

      public String getName() { return this.name; }
      public boolean isFavorite() { return this.favorite; }
      public int getCosmeticCount() { return this.cosmeticCount; }
   }

   private final String username;
   private final boolean online;
   private final String rankName;
   private final int logoColor;
   private final int plusColor;
   private final boolean hasAllCosmetics;
   private final List<Cosmetic> owned;
   private final List<Cosmetic> equipped;
   private final List<Outfit> outfits;
   private final int ownedEmotes;
   private final int equippedEmotes;

   private LunarLocker(String username, boolean online, String rankName, int logoColor, int plusColor, boolean hasAllCosmetics,
         List<Cosmetic> owned, List<Cosmetic> equipped, List<Outfit> outfits, int ownedEmotes, int equippedEmotes) {
      this.username = username;
      this.online = online;
      this.rankName = rankName;
      this.logoColor = logoColor;
      this.plusColor = plusColor;
      this.hasAllCosmetics = hasAllCosmetics;
      this.owned = owned;
      this.equipped = equipped;
      this.outfits = outfits;
      this.ownedEmotes = ownedEmotes;
      this.equippedEmotes = equippedEmotes;
   }

   public String getUsername() { return this.username; }
   /** Whether the lookup session itself reached the Lunar websocket, not whether the player is in game. */
   public boolean isOnline() { return this.online; }
   public String getRankName() { return this.rankName; }
   public int getLogoColor() { return this.logoColor; }
   public int getPlusColor() { return this.plusColor; }
   public boolean hasAllCosmetics() { return this.hasAllCosmetics; }
   public List<Cosmetic> getOwned() { return this.owned; }
   public List<Cosmetic> getEquipped() { return this.equipped; }
   public List<Outfit> getOutfits() { return this.outfits; }
   /** Owned emote count, or -1 when the response had no emote data. */
   public int getOwnedEmotes() { return this.ownedEmotes; }
   public int getEquippedEmotes() { return this.equippedEmotes; }

   public static LunarLocker parse(String json) throws IOException {
      JsonObject root;
      try {
         root = new JsonParser().parse(json).getAsJsonObject();
      } catch (RuntimeException malformed) {
         throw new IOException("The Lunar locker API returned something that is not JSON.");
      }
      if (!ClientStatusReport.bool(root, "success") || !root.has("data") || !root.get("data").isJsonObject()) {
         String error = ClientStatusReport.string(root, "error");
         throw new IOException(error == null ? "The Lunar locker API returned no data." : "Lunar locker API: " + error);
      }
      JsonObject data = root.getAsJsonObject("data");
      JsonObject cosmetics = data.has("cosmetics") && data.get("cosmetics").isJsonObject() ? data.getAsJsonObject("cosmetics") : new JsonObject();
      List<Cosmetic> owned = new ArrayList<>();
      if (cosmetics.has("ownedCosmeticsDetailed") && cosmetics.get("ownedCosmeticsDetailed").isJsonArray()) {
         for (JsonElement element : cosmetics.getAsJsonArray("ownedCosmeticsDetailed")) {
            Cosmetic cosmetic = parseCosmetic(element);
            if (cosmetic != null) {
               owned.add(cosmetic);
            }
         }
      } else if (cosmetics.has("ownedCosmeticIds") && cosmetics.get("ownedCosmeticIds").isJsonArray()) {
         for (JsonElement element : cosmetics.getAsJsonArray("ownedCosmeticIds")) {
            if (element.isJsonPrimitive()) {
               int id = element.getAsInt();
               owned.add(new Cosmetic(id, nameFor(id, null), 0L));
            }
         }
      }
      List<Cosmetic> equipped = new ArrayList<>();
      if (cosmetics.has("equippedCosmeticsDetailed") && cosmetics.get("equippedCosmeticsDetailed").isJsonArray()) {
         for (JsonElement element : cosmetics.getAsJsonArray("equippedCosmeticsDetailed")) {
            Cosmetic cosmetic = parseCosmetic(element);
            if (cosmetic != null) {
               equipped.add(cosmetic);
            }
         }
      }
      List<Outfit> outfits = new ArrayList<>();
      if (cosmetics.has("outfits") && cosmetics.get("outfits").isJsonArray()) {
         for (JsonElement element : cosmetics.getAsJsonArray("outfits")) {
            if (element.isJsonObject()) {
               JsonObject outfit = element.getAsJsonObject();
               String name = ClientStatusReport.string(outfit, "name");
               int count = outfit.has("cosmetics") && outfit.get("cosmetics").isJsonArray() ? outfit.getAsJsonArray("cosmetics").size() : 0;
               outfits.add(new Outfit(name == null || name.isEmpty() ? "Unnamed outfit" : name, ClientStatusReport.bool(outfit, "favorite"), count));
            }
         }
      }
      int ownedEmotes = -1;
      int equippedEmotes = -1;
      if (data.has("emotes") && data.get("emotes").isJsonObject()) {
         JsonObject emotes = data.getAsJsonObject("emotes");
         ownedEmotes = arraySize(emotes, "ownedEmoteIds");
         if (ownedEmotes < 0) {
            ownedEmotes = arraySize(emotes, "ownedEmotes");
         }
         equippedEmotes = arraySize(emotes, "equippedEmoteIds");
      }
      String rank = ClientStatusReport.string(cosmetics, "rankName");
      return new LunarLocker(ClientStatusReport.string(data, "username"), ClientStatusReport.bool(data, "online"),
         rank == null || rank.isEmpty() ? "None" : rank, color(cosmetics, "logoColor"), color(cosmetics, "plusColor"),
         ClientStatusReport.bool(cosmetics, "hasAllCosmeticsFlag"), Collections.unmodifiableList(owned), Collections.unmodifiableList(equipped),
         Collections.unmodifiableList(outfits), ownedEmotes, equippedEmotes);
   }

   private static Cosmetic parseCosmetic(JsonElement element) {
      if (!element.isJsonObject()) {
         return null;
      }
      JsonObject object = element.getAsJsonObject();
      int id = ClientStatusReport.integer(object, "cosmeticId", -1);
      if (id < 0) {
         return null;
      }
      long expiresAt = 0L;
      if (object.has("expiresAt") && object.get("expiresAt").isJsonObject()) {
         expiresAt = ClientStatusReport.longValue(object.getAsJsonObject("expiresAt"), "seconds", 0L) * 1000L;
      }
      return new Cosmetic(id, nameFor(id, ClientStatusReport.string(object, "name")), expiresAt);
   }

   private static String nameFor(int id, String name) {
      if (name != null && !name.isEmpty()) {
         LunarCosmeticCatalog.Entry entry = LunarCosmeticCatalog.get(id);
         return entry == null ? name : name + " (" + entry.getCategoryLabel() + ")";
      }
      return LunarCosmeticCatalog.describe(id);
   }

   private static int color(JsonObject object, String key) {
      JsonElement value = object.get(key);
      if (value == null || value.isJsonNull()) {
         return -1;
      }
      if (value.isJsonObject()) {
         return ClientStatusReport.integer(value.getAsJsonObject(), "color", -1);
      }
      return ClientStatusReport.integer(object, key, -1);
   }

   private static int arraySize(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonArray() ? value.getAsJsonArray().size() : -1;
   }
}
