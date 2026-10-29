package dev.pugrilla.altmanager.lunar;

import org.junit.Test;
import static org.junit.Assert.*;

public class LunarLockerTest {
   private static final String SAMPLE = "{\"success\":true,\"data\":{\"uuid\":\"d133720a-0994-49fe-9c0d-6b3311f182ad\",\"username\":\"Pugrilla\",\"online\":true,"
      + "\"sessionId\":\"abc\",\"cosmetics\":{\"settings\":{\"equippedCosmetics\":[{\"cosmeticId\":1}]},\"ownedCosmeticIds\":[1,2,424242],"
      + "\"ownedCosmetics\":[{\"cosmeticId\":1,\"grantedAt\":{\"seconds\":\"1700000000\",\"nanos\":0},\"expiresAt\":null},"
      + "{\"cosmeticId\":2,\"grantedAt\":null,\"expiresAt\":{\"seconds\":\"4102444800\",\"nanos\":0}}],"
      + "\"rankName\":\"Partner\",\"logoColor\":{\"color\":16711680},\"plusColor\":null,\"hasAllCosmeticsFlag\":false,"
      + "\"outfits\":[{\"name\":\"Main\",\"favorite\":true,\"cosmetics\":[{\"cosmeticId\":1},{\"cosmeticId\":2}]}],"
      + "\"ownedCosmeticsDetailed\":[{\"cosmeticId\":1,\"name\":\"YouTube Red\",\"grantedAt\":{\"seconds\":\"1700000000\"},\"expiresAt\":null},"
      + "{\"cosmeticId\":2,\"name\":\"Twitch Purple\",\"expiresAt\":{\"seconds\":\"4102444800\"}},{\"cosmeticId\":424242,\"name\":null}],"
      + "\"equippedCosmeticsDetailed\":[{\"cosmeticId\":1,\"name\":\"YouTube Red\",\"metadata\":null}],"
      + "\"catalogInfo\":{\"available\":true}},\"emotes\":{\"ownedEmoteIds\":[5,6,7],\"equippedEmoteIds\":[5],\"ownedEmotes\":[]}}}";

   @Test public void parsesLockerWithCatalogFallback() throws Exception {
      LunarLocker locker = LunarLocker.parse(SAMPLE);
      assertEquals("Pugrilla", locker.getUsername());
      assertTrue(locker.isOnline());
      assertEquals("Partner", locker.getRankName());
      assertEquals(0xFF0000, locker.getLogoColor());
      assertEquals(-1, locker.getPlusColor());
      assertEquals(3, locker.getOwned().size());
      assertEquals("YouTube Red (Cloak)", locker.getOwned().get(0).getName());
      assertEquals(0L, locker.getOwned().get(0).getExpiresAt());
      assertEquals(4102444800000L, locker.getOwned().get(1).getExpiresAt());
      assertEquals("Cosmetic #424242", locker.getOwned().get(2).getName());
      assertEquals(1, locker.getEquipped().size());
      assertEquals(1, locker.getOutfits().size());
      assertEquals("Main", locker.getOutfits().get(0).getName());
      assertTrue(locker.getOutfits().get(0).isFavorite());
      assertEquals(2, locker.getOutfits().get(0).getCosmeticCount());
      assertEquals(3, locker.getOwnedEmotes());
      assertEquals(1, locker.getEquippedEmotes());
   }

   @Test public void bundledCatalogResolvesKnownIds() {
      assertTrue(LunarCosmeticCatalog.size() > 4000);
      LunarCosmeticCatalog.Entry entry = LunarCosmeticCatalog.get(1);
      assertNotNull(entry);
      assertEquals("YouTube Red", entry.getName());
      assertEquals("Cloak", entry.getCategoryLabel());
      assertEquals("Dragon wings", LunarCosmeticCatalog.categoryLabel("dragon_wings"));
      assertEquals("Cosmetic #999999", LunarCosmeticCatalog.describe(999999));
   }

   @Test public void errorsAndBadUrlsAreReported() throws Exception {
      try {
         LunarLocker.parse("{\"success\":false,\"error\":\"User not found or authentication failed\",\"code\":\"USER_NOT_FOUND\"}");
         fail();
      } catch (java.io.IOException expected) {
         assertTrue(expected.getMessage().contains("authentication failed"));
      }
      assertEquals("http://localhost:3000", IntegrationApi.normalizeBaseUrl("http://localhost:3000///"));
      assertEquals("localhost:3000", IntegrationApi.hostOf("http://localhost:3000/"));
      assertEquals("privatemethod.xyz", IntegrationApi.hostOf("https://privatemethod.xyz/api"));
      assertFalse(IntegrationApi.isConfigured("https://privatemethod.xyz/api", " "));
      assertTrue(IntegrationApi.isConfigured("https://privatemethod.xyz/api", "key"));
      for (String bad : new String[]{"", "ftp://x", "localhost:3000", "http://user:pw@host"}) {
         try {
            IntegrationApi.normalizeBaseUrl(bad);
            fail(bad);
         } catch (java.io.IOException expected) {
         }
      }
   }
}
