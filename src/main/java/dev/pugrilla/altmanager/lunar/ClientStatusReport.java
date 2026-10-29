package dev.pugrilla.altmanager.lunar;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-client detection for one player as returned by the client status API ({@code GET /client/{uuid}}): whether
 * Lunar, Badlion, Essential and LabyMod saw the player, when that was checked, and the Lunar cosmetics and
 * Badlion badges that came with the observation.
 */
public final class ClientStatusReport {
   public static final String[] CLIENTS = {"lunar", "badlion", "essential", "labymod"};
   private final Map<String, Entry> entries;

   /** One client's result. {@link #getDetected()} is null when the lookup could not say either way. */
   public static final class Entry {
      private final String client;
      private final Boolean detected;
      private final String error;
      private final String source;
      private final long checkedAt;
      private final boolean cached;
      private final long cacheExpiresAt;
      private final List<Integer> cosmeticIds;
      private final int badgeId;
      private final int logoColor;
      private final int plusColor;
      private final boolean logoAlwaysShow;
      private final List<String> badges;

      private Entry(String client, Boolean detected, String error, String source, long checkedAt, boolean cached, long cacheExpiresAt,
            List<Integer> cosmeticIds, int badgeId, int logoColor, int plusColor, boolean logoAlwaysShow, List<String> badges) {
         this.client = client;
         this.detected = detected;
         this.error = error;
         this.source = source;
         this.checkedAt = checkedAt;
         this.cached = cached;
         this.cacheExpiresAt = cacheExpiresAt;
         this.cosmeticIds = cosmeticIds;
         this.badgeId = badgeId;
         this.logoColor = logoColor;
         this.plusColor = plusColor;
         this.logoAlwaysShow = logoAlwaysShow;
         this.badges = badges;
      }

      static Entry unknown(String client, String error) {
         return new Entry(client, null, error, null, 0L, false, 0L, Collections.emptyList(), -1, -1, -1, false, Collections.emptyList());
      }

      public String getClient() { return this.client; }
      public Boolean getDetected() { return this.detected; }
      /** Machine-readable reason when {@link #getDetected()} is null, such as {@code STATUS_PRIVATE}. */
      public String getError() { return this.error; }
      public String getSource() { return this.source; }
      /** Epoch millis of the observation, or 0 when unknown. */
      public long getCheckedAt() { return this.checkedAt; }
      public boolean isCached() { return this.cached; }
      public long getCacheExpiresAt() { return this.cacheExpiresAt; }
      /** Lunar cosmetic ids equipped in the default outfit, in wire order. */
      public List<Integer> getCosmeticIds() { return this.cosmeticIds; }
      public int getBadgeId() { return this.badgeId; }
      /** Packed RGB of the Lunar logo color, or -1. */
      public int getLogoColor() { return this.logoColor; }
      public int getPlusColor() { return this.plusColor; }
      public boolean isLogoAlwaysShow() { return this.logoAlwaysShow; }
      /** Badlion badge identifiers as "TYPE #id". */
      public List<String> getBadges() { return this.badges; }
   }

   private ClientStatusReport(Map<String, Entry> entries) {
      this.entries = entries;
   }

   public Entry get(String client) {
      Entry entry = this.entries.get(client);
      return entry == null ? Entry.unknown(client, "LOOKUP_PENDING") : entry;
   }

   public static String displayName(String client) {
      switch (client) {
         case "lunar":
            return "Lunar Client";
         case "badlion":
            return "Badlion Client";
         case "essential":
            return "Essential";
         case "labymod":
            return "LabyMod";
         default:
            return client;
      }
   }

   /** Plain-language explanation for an error code, matching what the Discord command shows. */
   public static String describeError(String error) {
      if (error == null) {
         return "Lookup is temporarily unavailable.";
      }
      switch (error) {
         case "NOT_IMPLEMENTED":
            return "Status lookup is not available for this client yet.";
         case "STATUS_PRIVATE":
            return "Status is private or access is restricted.";
         case "RATE_LIMITED":
            return "The status service is rate limited. Try again later.";
         case "SERVICE_ACCOUNT":
            return "This is the lookup service's own account, so it cannot be measured.";
         case "AMBIGUOUS_BADGE":
            return "Has a rank icon but not the regular Badlion badge, so presence is unclear.";
         case "AMBIGUOUS_PRESENCE":
            return "The signal was ambiguous.";
         case "LOOKUP_PENDING":
            return "Still checking. Reload in a moment.";
         case "BUSY":
            return "The status service is busy. Try again shortly.";
         default:
            return "Lookup is temporarily unavailable (" + error + ").";
      }
   }

   public static ClientStatusReport parse(String json) throws IOException {
      JsonObject root;
      try {
         root = new JsonParser().parse(json).getAsJsonObject();
      } catch (RuntimeException malformed) {
         throw new IOException("The client status API returned something that is not JSON.");
      }
      if (!bool(root, "success") || !root.has("clients") || !root.get("clients").isJsonObject()) {
         String error = string(root, "error");
         throw new IOException(error == null ? "The client status API returned no results." : "Client status API: " + error);
      }
      JsonObject clients = root.getAsJsonObject("clients");
      Map<String, Entry> entries = new LinkedHashMap<>();
      for (String client : CLIENTS) {
         JsonElement element = clients.get(client);
         entries.put(client, element != null && element.isJsonObject() ? parseEntry(client, element.getAsJsonObject()) : Entry.unknown(client, "LOOKUP_PENDING"));
      }
      return new ClientStatusReport(Collections.unmodifiableMap(entries));
   }

   private static Entry parseEntry(String client, JsonObject object) {
      JsonElement detectedElement = object.get("detected");
      Boolean detected = detectedElement != null && detectedElement.isJsonPrimitive() && detectedElement.getAsJsonPrimitive().isBoolean()
         ? detectedElement.getAsBoolean() : null;
      String error = string(object, "error");
      long cacheExpiresAt = 0L;
      if (object.has("cache") && object.get("cache").isJsonObject()) {
         cacheExpiresAt = instant(string(object.getAsJsonObject("cache"), "expiresAt"));
      }
      List<Integer> cosmeticIds = new ArrayList<>();
      List<String> badges = new ArrayList<>();
      int badgeId = -1;
      int logoColor = -1;
      int plusColor = -1;
      boolean logoAlwaysShow = false;
      if (object.has("details") && object.get("details").isJsonObject()) {
         JsonObject details = object.getAsJsonObject("details");
         badgeId = integer(details, "badgeId", -1);
         logoColor = integer(details, "logoColor", -1);
         plusColor = integer(details, "plusColor", -1);
         logoAlwaysShow = bool(details, "logoAlwaysShow");
         if (details.has("cosmetics") && details.get("cosmetics").isJsonArray()) {
            for (JsonElement cosmetic : details.getAsJsonArray("cosmetics")) {
               if (cosmetic.isJsonObject()) {
                  int id = integer(cosmetic.getAsJsonObject(), "cosmeticId", -1);
                  if (id >= 0) {
                     cosmeticIds.add(id);
                  }
               } else if (cosmetic.isJsonPrimitive() && cosmetic.getAsJsonPrimitive().isNumber()) {
                  cosmeticIds.add(cosmetic.getAsInt());
               }
            }
         }
         if (details.has("badges") && details.get("badges").isJsonArray()) {
            JsonArray array = details.getAsJsonArray("badges");
            for (JsonElement badge : array) {
               if (badge.isJsonObject()) {
                  String type = string(badge.getAsJsonObject(), "type");
                  int id = integer(badge.getAsJsonObject(), "id", -1);
                  if (type != null) {
                     badges.add(id >= 0 ? type + " #" + id : type);
                  }
               }
            }
         }
      }
      return new Entry(client, detected, error, string(object, "source"), instant(string(object, "checkedAt")), bool(object, "cached"),
         cacheExpiresAt, Collections.unmodifiableList(cosmeticIds), badgeId, logoColor, plusColor, logoAlwaysShow, Collections.unmodifiableList(badges));
   }

   private static long instant(String iso) {
      if (iso == null) {
         return 0L;
      }
      try {
         return Instant.parse(iso).toEpochMilli();
      } catch (RuntimeException malformed) {
         return 0L;
      }
   }

   static String string(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value == null || value.isJsonNull() || !value.isJsonPrimitive() ? null : value.getAsString();
   }

   static boolean bool(JsonObject object, String key) {
      JsonElement value = object.get(key);
      return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
   }

   /** Reads a number that may arrive as a JSON number or as a decimal string (protobuf int64 fields are serialized as strings). */
   static long longValue(JsonObject object, String key, long fallback) {
      JsonElement value = object.get(key);
      if (value == null || !value.isJsonPrimitive()) {
         return fallback;
      }
      try {
         return value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : Long.parseLong(value.getAsString().trim());
      } catch (RuntimeException malformed) {
         return fallback;
      }
   }

   static int integer(JsonObject object, String key, int fallback) {
      JsonElement value = object.get(key);
      if (value == null || !value.isJsonPrimitive()) {
         return fallback;
      }
      try {
         return value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : Integer.parseInt(value.getAsString());
      } catch (RuntimeException malformed) {
         return fallback;
      }
   }
}
