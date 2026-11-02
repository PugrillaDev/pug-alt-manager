package dev.pugrilla.altmanager.network;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/** Opens a TCP stream to a destination through a SOCKS5 or HTTP CONNECT proxy, blocking until the tunnel is ready. */
public final class ProxyTunnel {
   private static final Pattern IPV4_LITERAL = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
   private static final String[] SOCKS_REPLIES = {
      "succeeded", "general failure", "connection not allowed by ruleset", "network unreachable", "host unreachable",
      "connection refused", "TTL expired", "command not supported", "address type not supported"
   };

   private ProxyTunnel() {
   }

   /** Returns a connected socket whose stream reaches {@code host:port}; the caller owns and closes it. */
   public static Socket open(ProxyConfig proxy, String host, int port, int timeoutMs) throws IOException {
      Socket socket = new Socket();
      boolean ready = false;
      try {
         socket.setTcpNoDelay(true);
         try {
            socket.connect(new InetSocketAddress(proxy.getHost(), proxy.getPort()), timeoutMs);
         } catch (IOException unreachable) {
            throw new RouteException("Could not reach the proxy " + proxy.getAddress() + " (" + describe(unreachable) + ").", unreachable);
         }
         socket.setSoTimeout(timeoutMs);
         if (proxy.getType() == ProxyConfig.Type.SOCKS5) {
            socks5(socket, proxy, host, port);
         } else {
            httpConnect(socket, proxy, host, port);
         }
         socket.setSoTimeout(0);
         ready = true;
         return socket;
      } catch (RouteException failure) {
         throw failure;
      } catch (IOException failure) {
         throw new RouteException("The proxy " + proxy.getAddress() + " stopped responding (" + describe(failure) + ").", failure);
      } finally {
         if (!ready) {
            try {
               socket.close();
            } catch (IOException ignored) {
            }
         }
      }
   }

   private static void socks5(Socket socket, ProxyConfig proxy, String host, int port) throws IOException {
      InputStream in = socket.getInputStream();
      OutputStream out = socket.getOutputStream();
      if (proxy.hasCredentials()) {
         out.write(new byte[]{5, 2, 0, 2});
      } else {
         out.write(new byte[]{5, 1, 0});
      }
      out.flush();
      if (readByte(in) != 5) {
         throw new RouteException("The proxy " + proxy.getAddress() + " is not a SOCKS5 proxy. Try HTTP.");
      }
      int method = readByte(in);
      if (method == 2) {
         byte[] user = proxy.getUsername().getBytes(StandardCharsets.UTF_8);
         byte[] pass = proxy.getPassword().getBytes(StandardCharsets.UTF_8);
         if (user.length > 255 || pass.length > 255) {
            throw new RouteException("The proxy username or password is too long for SOCKS5.");
         }
         ByteArrayOutputStream auth = new ByteArrayOutputStream();
         auth.write(1);
         auth.write(user.length);
         auth.write(user);
         auth.write(pass.length);
         auth.write(pass);
         out.write(auth.toByteArray());
         out.flush();
         readByte(in);
         if (readByte(in) != 0) {
            throw new RouteException("The proxy " + proxy.getAddress() + " rejected the username or password.");
         }
      } else if (method == 0xFF) {
         throw new RouteException(proxy.hasCredentials()
            ? "The proxy " + proxy.getAddress() + " accepted none of the sign-in methods."
            : "The proxy " + proxy.getAddress() + " needs a username and password.");
      } else if (method != 0) {
         throw new RouteException("The proxy " + proxy.getAddress() + " asked for an unsupported sign-in method.");
      }

      ByteArrayOutputStream request = new ByteArrayOutputStream();
      request.write(new byte[]{5, 1, 0});
      InetAddress literal = literal(host);
      if (literal instanceof Inet4Address) {
         request.write(1);
         request.write(literal.getAddress());
      } else if (literal instanceof Inet6Address) {
         request.write(4);
         request.write(literal.getAddress());
      } else {
         byte[] name = host.getBytes(StandardCharsets.US_ASCII);
         if (name.length > 255) {
            throw new RouteException("The server address is too long for SOCKS5.");
         }
         request.write(3);
         request.write(name.length);
         request.write(name);
      }
      request.write(port >> 8 & 0xFF);
      request.write(port & 0xFF);
      out.write(request.toByteArray());
      out.flush();

      readByte(in);
      int reply = readByte(in);
      readByte(in);
      int addressType = readByte(in);
      if (reply != 0) {
         String reason = reply < SOCKS_REPLIES.length ? SOCKS_REPLIES[reply] : "error " + reply;
         throw new RouteException("The proxy " + proxy.getAddress() + " could not reach the server: " + reason + ".");
      }
      int skip;
      if (addressType == 1) {
         skip = 4;
      } else if (addressType == 4) {
         skip = 16;
      } else if (addressType == 3) {
         skip = readByte(in);
      } else {
         throw new RouteException("The proxy " + proxy.getAddress() + " sent an invalid reply.");
      }
      readFully(in, skip + 2);
   }

   private static void httpConnect(Socket socket, ProxyConfig proxy, String host, int port) throws IOException {
      String target = (host.indexOf(':') >= 0 ? "[" + host + "]" : host) + ":" + port;
      StringBuilder request = new StringBuilder()
         .append("CONNECT ").append(target).append(" HTTP/1.1\r\n")
         .append("Host: ").append(target).append("\r\n");
      if (proxy.hasCredentials()) {
         String token = Base64.getEncoder().encodeToString((proxy.getUsername() + ":" + proxy.getPassword()).getBytes(StandardCharsets.UTF_8));
         request.append("Proxy-Authorization: Basic ").append(token).append("\r\n");
      }
      request.append("\r\n");
      OutputStream out = socket.getOutputStream();
      out.write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
      out.flush();

      String head = readHead(socket.getInputStream());
      String status = head.split("\r\n", 2)[0];
      String[] parts = status.split(" ", 3);
      if (parts.length < 2 || !parts[0].startsWith("HTTP/")) {
         throw new RouteException("The proxy " + proxy.getAddress() + " is not an HTTP proxy. Try SOCKS5.");
      }
      if (parts[1].equals("407")) {
         throw new RouteException(proxy.hasCredentials()
            ? "The proxy " + proxy.getAddress() + " rejected the username or password."
            : "The proxy " + proxy.getAddress() + " needs a username and password.");
      }
      if (!parts[1].startsWith("2")) {
         throw new RouteException("The proxy " + proxy.getAddress() + " refused the tunnel: " + status.substring(parts[0].length()).trim() + ".");
      }
   }

   /** Reads response headers byte by byte so nothing after the blank line is consumed. */
   private static String readHead(InputStream in) throws IOException {
      ByteArrayOutputStream head = new ByteArrayOutputStream();
      int matched = 0;
      while (matched < 4) {
         int b = readByte(in);
         head.write(b);
         if (head.size() > 16384) {
            throw new IOException("response headers too long");
         }
         matched = b == "\r\n\r\n".charAt(matched) ? matched + 1 : b == '\r' ? 1 : 0;
      }
      return new String(head.toByteArray(), StandardCharsets.ISO_8859_1);
   }

   static InetAddress literal(String host) {
      try {
         if (IPV4_LITERAL.matcher(host).matches() || host.indexOf(':') >= 0) {
            return InetAddress.getByName(host);
         }
      } catch (IOException notALiteral) {
      }
      return null;
   }

   private static int readByte(InputStream in) throws IOException {
      int b = in.read();
      if (b < 0) {
         throw new IOException("connection closed");
      }
      return b;
   }

   private static void readFully(InputStream in, int count) throws IOException {
      for (int i = 0; i < count; i++) {
         readByte(in);
      }
   }

   static String describe(IOException failure) {
      String message = failure.getMessage();
      if (failure instanceof java.net.SocketTimeoutException) {
         return "timed out";
      }
      if (failure instanceof java.net.UnknownHostException) {
         return "unknown host";
      }
      return message == null || message.isEmpty() ? failure.getClass().getSimpleName() : message.toLowerCase(java.util.Locale.ROOT);
   }
}
