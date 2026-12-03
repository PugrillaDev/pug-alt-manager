package dev.pugrilla.altmanager.auth;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pugrilla.altmanager.network.HttpRequestException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class XboxTokenResponse {
   private final String xboxIdentityToken;

   public XboxTokenResponse(String s) {
      this.xboxIdentityToken = s;
   }

   public String getXbl() {
      return this.xboxIdentityToken;
   }

   static XboxTokenResponse fromRedirect(URI uri) throws HttpRequestException {
      try {
         String encoded = parameter(uri.getRawQuery(), "accessToken");
         if (encoded == null) {
            encoded = parameter(uri.getRawFragment(), "accessToken");
         }
         if (encoded == null) {
            throw new IllegalArgumentException();
         }
         byte[] decoded;
         try {
            decoded = Base64.getDecoder().decode(encoded);
         } catch (IllegalArgumentException failure) {
            decoded = Base64.getUrlDecoder().decode(encoded);
         }
         for (JsonElement element : new JsonParser().parse(new String(decoded, StandardCharsets.UTF_8)).getAsJsonArray()) {
            JsonObject entry = element.getAsJsonObject();
            if ("rp://api.minecraftservices.com/".equals(entry.get("Item1").getAsString())) {
               JsonObject token = entry.getAsJsonObject("Item2");
               String userHash = token.getAsJsonObject("DisplayClaims").getAsJsonArray("xui")
                  .get(0).getAsJsonObject().get("uhs").getAsString();
               String value = token.get("Token").getAsString();
               if (!userHash.isEmpty() && !value.isEmpty()) {
                  return new XboxTokenResponse("XBL3.0 x=" + userHash + ";" + value);
               }
            }
         }
      } catch (Exception ignored) {
         // Never include the token-bearing redirect or decoded payload in an error.
      }
      throw new HttpRequestException("Cookie login returned no Minecraft Xbox token.");
   }

   private static String parameter(String query, String name) throws java.io.UnsupportedEncodingException {
      if (query != null) {
         for (String part : query.split("&")) {
            int separator = part.indexOf('=');
            if (separator >= 0 && name.equals(part.substring(0, separator))) {
               // Legacy callbacks can contain literal '+' characters in standard Base64.
               return URLDecoder.decode(part.substring(separator + 1).replace("+", "%2B"), "UTF-8");
            }
         }
      }
      return null;
   }
}
