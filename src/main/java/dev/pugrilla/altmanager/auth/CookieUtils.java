package dev.pugrilla.altmanager.auth;


import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.List;
public final class CookieUtils {
   public static final String MINECRAFT_SERVICES_BASE_URL = "https://api.minecraftservices.com/";
   public static List<Cookie> parseCookieHeader(String s) {
      List<Cookie> cookies = new ArrayList<>();
      for (String[] row : loginCookieRows(s)) {
         if (isLiveDomain(row[0])) {
            cookies.add(new Cookie(row[5], row.length == 6 ? "" : row[6]));
         }
      }
      return cookies;
   }

   /** Keep the Netscape representation so existing account repositories remain readable. */
   public static String normalizeCookieFile(String text) {
      StringBuilder result = new StringBuilder();
      for (String[] row : loginCookieRows(text)) {
         if (result.length() > 0) {
            result.append('\n');
         }
         result.append(String.join("\t", row));
      }
      return result.toString();
   }

   static List<String[]> loginCookieRows(String text) {
      List<String[]> rows = new ArrayList<>();
      for (String line : splitLines(text)) {
         if (line.startsWith("\uFEFF")) {
            line = line.substring(1);
         }
         if (line.startsWith("#") && !line.startsWith("#HttpOnly_")) {
            continue;
         }
         String[] row = line.split("\t", -1);
         if (row.length >= 6 && row.length <= 7 && !row[5].isEmpty() && isLoginDomain(row[0])) {
            rows.add(row);
         }
      }
      return rows;
   }

   static String cookieDomain(String domain) {
      String normalized = domain.startsWith("#HttpOnly_") ? domain.substring(10) : domain;
      return normalized.toLowerCase(java.util.Locale.ROOT);
   }

   private static boolean isLoginDomain(String domain) {
      String normalized = cookieDomain(domain);
      return isLiveDomain(normalized) || matchesDomain(normalized, "xboxlive.com")
         || matchesDomain(normalized, "microsoftonline.com");
   }

   public static boolean isLiveDomain(String domain) {
      return matchesDomain(cookieDomain(domain), "live.com");
   }

   private static boolean matchesDomain(String domain, String suffix) {
      return domain.equals(suffix) || domain.endsWith("." + suffix);
   }

   public static String[] splitLines(String s) {
      return s.split("\r\n|\n|\r");
   }
   public static void configureConnection(HttpURLConnection httpurlconnection) {
      httpurlconnection.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Ubuntu; Linux x86_64; rv:130.0) Gecko/20100101 Firefox/130.0");
      httpurlconnection.setConnectTimeout(5000);
      httpurlconnection.setReadTimeout(5000);
   }
}
