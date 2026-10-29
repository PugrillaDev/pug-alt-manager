package dev.pugrilla.altmanager.lunar;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.commons.io.IOUtils;

/**
 * HTTP access to the two optional companion services: the hosted client status API (any player, by UUID) and the
 * local LunarWebsocket locker API (the account's own locker, authenticated with its Minecraft token). Both are
 * configured under Preferences > Integrations and are never contacted unless a base URL and key are set.
 */
public final class IntegrationApi {
   public static final String DEFAULT_CLIENT_STATUS_URL = "https://privatemethod.xyz/api";
   public static final String DEFAULT_LUNAR_LOCKER_URL = "http://localhost:3000";

   private IntegrationApi() {
   }

   public static boolean isConfigured(String baseUrl, String apiKey) {
      return baseUrl != null && !baseUrl.trim().isEmpty() && apiKey != null && !apiKey.trim().isEmpty();
   }

   /** Validates the base URL: http or https, no credentials, trailing slashes removed. */
   public static String normalizeBaseUrl(String baseUrl) throws IOException {
      if (baseUrl == null || baseUrl.trim().isEmpty()) {
         throw new IOException("No API URL is set.");
      }
      String trimmed = baseUrl.trim();
      while (trimmed.endsWith("/")) {
         trimmed = trimmed.substring(0, trimmed.length() - 1);
      }
      URI uri;
      try {
         uri = URI.create(trimmed);
      } catch (RuntimeException malformed) {
         throw new IOException("The API URL is not a valid URL.");
      }
      if (uri.getScheme() == null || !(uri.getScheme().equalsIgnoreCase("http") || uri.getScheme().equalsIgnoreCase("https"))
         || uri.getHost() == null || uri.getUserInfo() != null) {
         throw new IOException("The API URL must start with http:// or https:// and name a host.");
      }
      return trimmed;
   }

   public static String hostOf(String baseUrl) {
      try {
         URI uri = URI.create(normalizeBaseUrl(baseUrl));
         return uri.getPort() == -1 ? uri.getHost() : uri.getHost() + ":" + uri.getPort();
      } catch (IOException | RuntimeException invalid) {
         return baseUrl;
      }
   }

   /** Lunar / Badlion / Essential / LabyMod detection for any player. The key goes in both header styles the service accepts. */
   public static ClientStatusReport fetchClientStatus(String baseUrl, String apiKey, UUID uuid) throws IOException {
      String url = normalizeBaseUrl(baseUrl) + "/client/" + uuid;
      HttpURLConnection connection = open(url, 8000, 30000);
      connection.setRequestProperty("api-key", apiKey.trim());
      connection.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
      Response response = send(connection, baseUrl);
      if (response.status == 401 || response.status == 403) {
         throw new IOException("The client status API rejected the API key.");
      }
      if (response.status == 429) {
         throw new IOException("The client status API is rate limited. Try again later.");
      }
      if (response.status == 400) {
         throw new IOException("The client status API rejected the UUID.");
      }
      if (response.status != 200 && response.status != 503) {
         throw new IOException("The client status API answered HTTP " + response.status + ".");
      }
      return ClientStatusReport.parse(response.body);
   }

   /** The account's own Lunar locker through the LunarWebsocket project; it signs in to Lunar with the account token. */
   public static LunarLocker fetchLunarLocker(String baseUrl, String apiKey, UUID uuid, String accessToken) throws IOException {
      String url = normalizeBaseUrl(baseUrl) + "/user/" + uuid + "/profile";
      HttpURLConnection connection = open(url, 8000, 120000);
      connection.setRequestProperty("X-API-Key", apiKey.trim());
      connection.setRequestProperty("X-Minecraft-Access-Token", accessToken);
      Response response = send(connection, baseUrl);
      if (response.status == 401 || response.status == 403) {
         String error = errorCode(response.body);
         throw new IOException("UUID_MISMATCH".equals(error)
            ? "The Lunar locker API signed in as a different account than expected."
            : "The Lunar locker API rejected the API key.");
      }
      if (response.status == 404) {
         throw new IOException("The Lunar locker API could not sign this account in to Lunar.");
      }
      if (response.status == 429) {
         throw new IOException("Lunar is rate limiting sign-ins. Try again later.");
      }
      if (response.status != 200) {
         String error = errorCode(response.body);
         throw new IOException("The Lunar locker API answered HTTP " + response.status + (error == null ? "." : " (" + error + ")."));
      }
      return LunarLocker.parse(response.body);
   }

   private static final class Response {
      final int status;
      final String body;

      Response(int status, String body) {
         this.status = status;
         this.body = body;
      }
   }

   private static HttpURLConnection open(String url, int connectTimeout, int readTimeout) throws IOException {
      HttpURLConnection connection = (HttpURLConnection)URI.create(url).toURL().openConnection();
      connection.setConnectTimeout(connectTimeout);
      connection.setReadTimeout(readTimeout);
      connection.setInstanceFollowRedirects(false);
      connection.setRequestMethod("GET");
      connection.setRequestProperty("Accept", "application/json");
      connection.setRequestProperty("User-Agent", "PugAltManager");
      return connection;
   }

   private static Response send(HttpURLConnection connection, String baseUrl) throws IOException {
      try {
         int status = connection.getResponseCode();
         InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
         try (InputStream input = stream) {
            return new Response(status, input == null ? "" : IOUtils.toString(input, StandardCharsets.UTF_8));
         }
      } catch (ConnectException | UnknownHostException unreachable) {
         throw new IOException("Could not reach " + hostOf(baseUrl) + ". Is the server running?");
      } catch (SocketTimeoutException timeout) {
         throw new IOException("Timed out waiting for " + hostOf(baseUrl) + ".");
      } finally {
         connection.disconnect();
      }
   }

   private static String errorCode(String body) {
      try {
         com.google.gson.JsonObject object = new com.google.gson.JsonParser().parse(body).getAsJsonObject();
         String code = ClientStatusReport.string(object, "code");
         return code != null ? code : ClientStatusReport.string(object, "error");
      } catch (RuntimeException malformed) {
         return null;
      }
   }
}
