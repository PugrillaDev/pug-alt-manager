package dev.pugrilla.altmanager.network;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.storage.FileStorageManager;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.authlib.GameProfile;
import io.netty.bootstrap.AbstractBootstrap;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.oio.OioEventLoopGroup;
import io.netty.channel.socket.oio.OioSocketChannel;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;

/**
 * Every outgoing server connection passes through here: vanilla's via the coremod's rewrite of
 * {@code NetworkManager}, and the Hypixel ban check directly. It applies the joining account's proxy and stops
 * joins that would break an IP lock, before any packet reaches the server.
 */
public final class ConnectionRouter {
   private static final int PROXY_TIMEOUT_MS = 10000;
   private static final String SERVER_LIST_PINGER = "net.minecraft.client.network.OldServerPinger";
   private static volatile AltManager manager;
   private static EventLoopGroup proxyGroup;
   private static Field handlerField;

   private ConnectionRouter() {
   }

   public static void install(AltManager altManager) {
      manager = altManager;
   }

   /** Called by {@code NetworkManager.func_181124_a} in place of {@code Bootstrap.connect(InetAddress, int)}. */
   public static ChannelFuture connect(Bootstrap bootstrap, InetAddress address, int port) throws IOException {
      AltManager altManager = manager;
      if (altManager == null) {
         return bootstrap.connect(address, port);
      }
      GameProfile profile = Minecraft.getMinecraft().getSession().getProfile();
      return route(altManager, bootstrap, address, port, profile.getId(), profile.getName(), isServerListPing());
   }

   /**
    * Connects {@code bootstrap} for {@code account}. Server list pings carry no account, so they use the proxy
    * but skip the lock check.
    */
   public static ChannelFuture route(AltManager altManager, Bootstrap bootstrap, InetAddress address, int port, UUID account, String name, boolean ping) throws IOException {
      if (isLocal(address)) {
         return bootstrap.connect(address, port);
      }
      FileStorageManager storage = altManager.getStorageManager();
      NetworkProfile own = account == null ? NetworkProfile.NONE : storage.getNetworkProfile(account);
      ProxyConfig proxy = own.getProxy();
      if (!ping) {
         enforceLocks(altManager, storage.getIpLocks(), account, name, proxy);
      }
      if (proxy == null) {
         return bootstrap.connect(address, port);
      }
      Socket socket = ProxyTunnel.open(proxy, address.getHostAddress(), port, PROXY_TIMEOUT_MS);
      try {
         OioSocketChannel channel = new OioSocketChannel(socket);
         channel.pipeline().addLast(handler(bootstrap));
         if (!ping) {
            altManager.getLogger().info("Connecting {} through its {} proxy", name, proxy.getType().getLabel());
         }
         return proxyGroup().register(channel);
      } catch (RuntimeException | Error failure) {
         socket.close();
         throw failure;
      }
   }

   private static void enforceLocks(AltManager altManager, Map<UUID, NetworkProfile> locks, UUID account, String name, ProxyConfig proxy) throws IOException {
      if (locks.isEmpty()) {
         return;
      }
      String ip;
      try {
         ip = PublicIpLookup.lookup(proxy);
      } catch (IOException failure) {
         altManager.getLogger().warn("IP lock check failed: {}", failure.getMessage());
         throw new RouteException("Stopped to protect your IP locks: " + failure.getMessage()
            + " The alt manager needs to see which IP you are on before joining.", failure);
      }
      String blocked = IpLockPolicy.check(account, name, locks, ip);
      if (blocked != null) {
         altManager.getLogger().info("Blocked {} from joining: {}", name, blocked);
         throw new RouteException(blocked);
      }
   }

   private static boolean isLocal(InetAddress address) {
      return address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress() || address.isAnyLocalAddress();
   }

   private static boolean isServerListPing() {
      for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
         if (frame.getClassName().startsWith(SERVER_LIST_PINGER)) {
            return true;
         }
      }
      return false;
   }

   /** The channel initializer vanilla gave the bootstrap; Netty 4.0 exposes it only to its own package. */
   private static synchronized ChannelHandler handler(Bootstrap bootstrap) throws IOException {
      try {
         if (handlerField == null) {
            Field field = AbstractBootstrap.class.getDeclaredField("handler");
            field.setAccessible(true);
            handlerField = field;
         }
         ChannelHandler handler = (ChannelHandler)handlerField.get(bootstrap);
         if (handler == null) {
            throw new IOException("connection has no channel handler");
         }
         return handler;
      } catch (ReflectiveOperationException failure) {
         throw new IOException("cannot read the connection's channel handler", failure);
      }
   }

   private static synchronized EventLoopGroup proxyGroup() {
      if (proxyGroup == null) {
         proxyGroup = new OioEventLoopGroup(0, new ThreadFactoryBuilder().setNameFormat("Pug Alt Manager Proxy #%d").setDaemon(true).build());
      }
      return proxyGroup;
   }
}
