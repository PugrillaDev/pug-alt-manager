package dev.pugrilla.altmanager.auth;

import dev.pugrilla.altmanager.network.HttpRequest;
import dev.pugrilla.altmanager.network.HttpRequestException;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** A single login owns its cookies; nothing is installed as the JVM's default CookieHandler. */
public final class CookieLoginRequest implements HttpRequest {
   static final URI LOGIN_URI = URI.create("https://sisu.xboxlive.com/connect/XboxLive/"
      + "?state=login&cobrandId=8058f65d-ce06-4c30-9559-473c9275a65d&tid=896928775"
      + "&ru=https://www.minecraft.net/en-us/login?return_url=https%3A%2F%2Fwww.minecraft.net%2Fen-us%2Fmsaprofile%2Fmygames%2Feditprofile&aid=1142970254");
   private static final int MAX_REDIRECTS = 12;
   private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ORIGINAL_SERVER);
   private final ConnectionFactory connections;

   public CookieLoginRequest(String cookieFile) {
      this(cookieFile, uri -> (HttpURLConnection) uri.toURL().openConnection());
   }

   CookieLoginRequest(String cookieFile, ConnectionFactory connections) {
      this.connections = connections;
      long now = System.currentTimeMillis() / 1000L;
      for (String[] row : CookieUtils.loginCookieRows(cookieFile)) {
         try {
            long expires = Long.parseLong(row[4]);
            if (expires > 0 && expires <= now) {
               continue;
            }
            String domain = CookieUtils.cookieDomain(row[0]);
            String host = domain.startsWith(".") ? domain.substring(1) : domain;
            HttpCookie cookie = new HttpCookie(row[5], row.length == 6 ? "" : row[6]);
            cookie.setVersion(0);
            cookie.setDomain(Boolean.parseBoolean(row[1]) ? "." + host : host);
            cookie.setPath(row[2].startsWith("/") ? row[2] : "/");
            cookie.setSecure(Boolean.parseBoolean(row[3]));
            cookie.setHttpOnly(row[0].startsWith("#HttpOnly_"));
            cookie.setMaxAge(expires > 0 ? expires - now : -1);
            cookies.getCookieStore().add(URI.create("https://" + host + "/"), cookie);
         } catch (IllegalArgumentException ignored) {
            // A malformed row must not prevent importing the other cookies in the file.
         }
      }
   }

   @Override
   public XboxTokenResponse send() throws HttpRequestException {
      URI uri = LOGIN_URI;
      try {
         for (int hop = 0; hop < MAX_REDIRECTS; hop++) {
            if (!isAllowed(uri)) {
               throw new Failure(FailureType.INVALID_RESPONSE);
            }
            if (isCallback(uri)) {
               return XboxTokenResponse.fromRedirect(uri);
            }
            HttpURLConnection connection = connections.open(uri);
            try {
               CookieUtils.configureConnection(connection);
               connection.setInstanceFollowRedirects(false);
               for (Map.Entry<String, List<String>> header : cookies.get(uri, Collections.emptyMap()).entrySet()) {
                  connection.setRequestProperty(header.getKey(), String.join("; ", header.getValue()));
               }
               int status = connection.getResponseCode();
               cookies.put(uri, connection.getHeaderFields());
               if (status == 429) {
                  throw new Failure(FailureType.RATE_LIMITED);
               }
               if (status >= 500) {
                  throw new Failure(FailureType.NETWORK_ERROR);
               }
               if (status == 200 || status == 401 || status == 403) {
                  // Login, consent and verification pages need the user's browser.
                  throw new Failure(FailureType.BROWSER_SIGN_IN_REQUIRED);
               }
               String location = connection.getHeaderField("Location");
               if (!isRedirect(status) || location == null || location.trim().isEmpty()) {
                  throw new Failure(FailureType.INVALID_RESPONSE);
               }
               uri = uri.resolve(location.trim().replace(" ", "%20"));
            } finally {
               connection.disconnect();
            }
         }
         throw new Failure(FailureType.INVALID_RESPONSE);
      } catch (IOException failure) {
         // Exception messages can include OAuth codes or cookies. Keep them out of logs/UI.
         throw new Failure(FailureType.NETWORK_ERROR);
      } catch (IllegalArgumentException failure) {
         throw new Failure(FailureType.INVALID_RESPONSE);
      }
   }

   private static boolean isRedirect(int status) {
      return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
   }

   private static boolean isCallback(URI uri) {
      return "www.minecraft.net".equalsIgnoreCase(uri.getHost()) || "minecraft.net".equalsIgnoreCase(uri.getHost());
   }

   private static boolean isAllowed(URI uri) {
      if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo() != null
         || (uri.getPort() != -1 && uri.getPort() != 443)) {
         return false;
      }
      String host = uri.getHost();
      return "sisu.xboxlive.com".equalsIgnoreCase(host) || "login.microsoftonline.com".equalsIgnoreCase(host)
         || "login.live.com".equalsIgnoreCase(host) || isCallback(uri);
   }

   interface ConnectionFactory {
      HttpURLConnection open(URI uri) throws IOException;
   }

   public enum FailureType { BROWSER_SIGN_IN_REQUIRED, RATE_LIMITED, NETWORK_ERROR, INVALID_RESPONSE }

   public static final class Failure extends HttpRequestException {
      private final FailureType type;

      private Failure(FailureType type) {
         super("Cookie login: " + type.name());
         this.type = type;
      }

      public FailureType getType() {
         return type;
      }
   }
}
