package dev.pugrilla.altmanager.network;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Finds the public IP a server sees, either directly or through an account's proxy, by asking a plain-text
 * IP echo service over the same route. Plain HTTP keeps it working on the old Java 8 runtimes Minecraft ships.
 */
public final class PublicIpLookup {
   private static final String[] SERVICES = {"checkip.amazonaws.com", "api.ipify.org"};
   private static final Pattern IP = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}|[0-9A-Fa-f:]{2,39}");
   private static final long CACHE_MS = 60_000L;
   private static final int TIMEOUT_MS = 8000;
   private static final Map<String, Cached> CACHE = new ConcurrentHashMap<>();

   private static final class Cached {
      final String ip;
      final long at;

      Cached(String ip, long at) {
         this.ip = ip;
         this.at = at;
      }
   }

   private PublicIpLookup() {
   }

   /** The exit IP for the route, reusing a lookup from the last minute. */
   public static String lookup(ProxyConfig proxy) throws IOException {
      String key = proxy == null ? "direct" : proxy.cacheKey();
      Cached cached = CACHE.get(key);
      if (cached != null && System.currentTimeMillis() - cached.at < CACHE_MS) {
         return cached.ip;
      }
      return lookupFresh(proxy);
   }

   public static String lookupFresh(ProxyConfig proxy) throws IOException {
      String key = proxy == null ? "direct" : proxy.cacheKey();
      IOException last = null;
      for (String service : SERVICES) {
         try {
            String ip = query(proxy, service);
            CACHE.put(key, new Cached(ip, System.currentTimeMillis()));
            return ip;
         } catch (RouteException proxyFailure) {
            throw proxyFailure;
         } catch (IOException failure) {
            last = failure;
         }
      }
      throw new RouteException("Could not look up the public IP (" + ProxyTunnel.describe(last) + ").", last);
   }

   public static void forget() {
      CACHE.clear();
   }

   private static String query(ProxyConfig proxy, String host) throws IOException {
      Socket socket;
      if (proxy == null) {
         socket = new Socket();
         try {
            socket.connect(new InetSocketAddress(host, 80), TIMEOUT_MS);
         } catch (IOException failure) {
            socket.close();
            throw failure;
         }
      } else {
         socket = ProxyTunnel.open(proxy, host, 80, TIMEOUT_MS);
      }
      try {
         socket.setSoTimeout(TIMEOUT_MS);
         String request = "GET / HTTP/1.0\r\nHost: " + host + "\r\nUser-Agent: PugAltManager\r\nAccept: text/plain\r\n\r\n";
         socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
         socket.getOutputStream().flush();
         InputStream in = socket.getInputStream();
         ByteArrayOutputStream response = new ByteArrayOutputStream();
         byte[] buffer = new byte[1024];
         int read;
         while ((read = in.read(buffer)) >= 0 && response.size() < 8192) {
            response.write(buffer, 0, read);
         }
         return parseResponse(new String(response.toByteArray(), StandardCharsets.ISO_8859_1));
      } finally {
         socket.close();
      }
   }

   static String parseResponse(String response) throws IOException {
      int split = response.indexOf("\r\n\r\n");
      if (split < 0 || !response.startsWith("HTTP/") || !response.split(" ", 3)[1].equals("200")) {
         throw new IOException("unexpected reply from the IP service");
      }
      String body = response.substring(split + 4).trim();
      if (!IP.matcher(body).matches()) {
         throw new IOException("the IP service sent no address");
      }
      return body;
   }
}
