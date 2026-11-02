package dev.pugrilla.altmanager.network;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;
import static org.junit.Assert.*;

/** Runs the tunnel against minimal in-process SOCKS5 and HTTP CONNECT proxies that echo after the handshake. */
public class ProxyTunnelTest {
   private ServerSocket server;

   @After public void close() throws IOException {
      if (this.server != null) {
         this.server.close();
      }
   }

   private interface Handshake {
      String run(DataInputStream in, OutputStream out) throws IOException;
   }

   /** Accepts one client, runs the handshake, then echoes; completes with what the handshake recorded. */
   private CompletableFuture<String> proxy(Handshake handshake) throws IOException {
      this.server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
      CompletableFuture<String> seen = new CompletableFuture<>();
      Thread thread = new Thread(() -> {
         try (Socket client = this.server.accept()) {
            DataInputStream in = new DataInputStream(client.getInputStream());
            OutputStream out = client.getOutputStream();
            String recorded = handshake.run(in, out);
            seen.complete(recorded);
            if (recorded != null) {
               int b;
               while ((b = in.read()) >= 0) {
                  out.write(b);
                  out.flush();
               }
            }
         } catch (IOException failure) {
            seen.completeExceptionally(failure);
         }
      });
      thread.setDaemon(true);
      thread.start();
      return seen;
   }

   private ProxyConfig config(ProxyConfig.Type type, String user, String pass) {
      return new ProxyConfig(type, "127.0.0.1", this.server.getLocalPort(), user, pass);
   }

   private static void assertEchoes(Socket socket) throws IOException {
      socket.setSoTimeout(3000);
      socket.getOutputStream().write("ping".getBytes(StandardCharsets.US_ASCII));
      byte[] reply = new byte[4];
      new DataInputStream(socket.getInputStream()).readFully(reply);
      assertEquals("ping", new String(reply, StandardCharsets.US_ASCII));
   }

   private static String socks5(DataInputStream in, OutputStream out, String user, String pass) throws IOException {
      assertEquals(5, in.read());
      int methods = in.read();
      byte[] offered = new byte[methods];
      in.readFully(offered);
      StringBuilder recorded = new StringBuilder();
      if (user != null) {
         out.write(new byte[]{5, 2});
         assertEquals(1, in.read());
         byte[] name = new byte[in.read()];
         in.readFully(name);
         byte[] secret = new byte[in.read()];
         in.readFully(secret);
         boolean ok = new String(name, StandardCharsets.UTF_8).equals(user) && new String(secret, StandardCharsets.UTF_8).equals(pass);
         out.write(new byte[]{1, (byte)(ok ? 0 : 1)});
         if (!ok) {
            return null;
         }
         recorded.append("auth ");
      } else {
         out.write(new byte[]{5, 0});
      }
      assertEquals(5, in.read());
      assertEquals(1, in.read());
      assertEquals(0, in.read());
      int type = in.read();
      if (type == 3) {
         byte[] host = new byte[in.read()];
         in.readFully(host);
         recorded.append(new String(host, StandardCharsets.US_ASCII));
      } else {
         byte[] address = new byte[type == 1 ? 4 : 16];
         in.readFully(address);
         recorded.append(InetAddress.getByAddress(address).getHostAddress());
      }
      recorded.append(':').append(in.readUnsignedShort());
      out.write(new byte[]{5, 0, 0, 1, 0, 0, 0, 0, 0, 0});
      out.flush();
      return recorded.toString();
   }

   private static String readHead(DataInputStream in) throws IOException {
      StringBuilder head = new StringBuilder();
      while (!head.toString().endsWith("\r\n\r\n")) {
         head.append((char)in.read());
      }
      return head.toString();
   }

   @Test public void socks5SendsIpDestination() throws Exception {
      CompletableFuture<String> seen = this.proxy((in, out) -> socks5(in, out, null, null));
      try (Socket socket = ProxyTunnel.open(this.config(ProxyConfig.Type.SOCKS5, "", ""), "172.65.234.205", 25565, 3000)) {
         assertEchoes(socket);
      }
      assertEquals("172.65.234.205:25565", seen.get(3, TimeUnit.SECONDS));
   }

   @Test public void socks5AuthenticatesAndSendsHostnames() throws Exception {
      CompletableFuture<String> seen = this.proxy((in, out) -> socks5(in, out, "alice", "hunter2"));
      try (Socket socket = ProxyTunnel.open(this.config(ProxyConfig.Type.SOCKS5, "alice", "hunter2"), "checkip.amazonaws.com", 80, 3000)) {
         assertEchoes(socket);
      }
      assertEquals("auth checkip.amazonaws.com:80", seen.get(3, TimeUnit.SECONDS));
   }

   @Test public void socks5ReportsRejectedCredentials() throws Exception {
      this.proxy((in, out) -> socks5(in, out, "alice", "hunter2"));
      RouteException failure = assertThrows(RouteException.class,
         () -> ProxyTunnel.open(this.config(ProxyConfig.Type.SOCKS5, "alice", "wrong"), "example.com", 80, 3000));
      assertTrue(failure.toString(), failure.toString().contains("rejected the username or password"));
   }

   @Test public void httpConnectTunnelsWithBasicAuth() throws Exception {
      CompletableFuture<String> seen = this.proxy((in, out) -> {
         String head = readHead(in);
         out.write("HTTP/1.1 200 Connection established\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
         out.flush();
         return head;
      });
      try (Socket socket = ProxyTunnel.open(this.config(ProxyConfig.Type.HTTP, "bob", "pw"), "mc.hypixel.net", 25565, 3000)) {
         assertEchoes(socket);
      }
      String head = seen.get(3, TimeUnit.SECONDS);
      assertTrue(head, head.startsWith("CONNECT mc.hypixel.net:25565 HTTP/1.1\r\n"));
      assertTrue(head, head.contains("Proxy-Authorization: Basic Ym9iOnB3\r\n"));
   }

   @Test public void httpConnectReportsMissingCredentials() throws Exception {
      this.proxy((in, out) -> {
         readHead(in);
         out.write("HTTP/1.1 407 Proxy Authentication Required\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
         out.flush();
         return null;
      });
      RouteException failure = assertThrows(RouteException.class,
         () -> ProxyTunnel.open(this.config(ProxyConfig.Type.HTTP, "", ""), "example.com", 80, 3000));
      assertTrue(failure.toString(), failure.toString().contains("needs a username and password"));
   }

   @Test public void unreachableProxyHidesTheAddress() throws Exception {
      this.server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
      int port = this.server.getLocalPort();
      this.server.close();
      RouteException failure = assertThrows(RouteException.class,
         () -> ProxyTunnel.open(new ProxyConfig(ProxyConfig.Type.SOCKS5, "127.0.0.1", port, "", ""), "example.com", 80, 2000));
      assertTrue(failure.toString(), failure.toString().startsWith("Could not reach the proxy ("));
      assertFalse("the proxy address must not show on screen", failure.toString().contains("127.0.0.1"));
   }

   @Test public void ipServiceRepliesAreParsed() throws Exception {
      assertEquals("203.0.113.5", PublicIpLookup.parseResponse("HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\n\r\n203.0.113.5\n"));
      assertThrows(IOException.class, () -> PublicIpLookup.parseResponse("HTTP/1.1 503 Busy\r\n\r\n"));
      assertThrows(IOException.class, () -> PublicIpLookup.parseResponse("HTTP/1.1 200 OK\r\n\r\n<html>hi</html>"));
   }
}
