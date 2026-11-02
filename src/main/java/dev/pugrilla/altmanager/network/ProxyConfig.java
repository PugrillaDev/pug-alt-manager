package dev.pugrilla.altmanager.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Locale;

/** A SOCKS5 or HTTP CONNECT proxy that an account's server connections go through. */
public final class ProxyConfig {
   public enum Type {
      SOCKS5("SOCKS5"),
      HTTP("HTTP");

      private final String label;

      Type(String label) {
         this.label = label;
      }

      public String getLabel() {
         return this.label;
      }

      public Type next() {
         return values()[(this.ordinal() + 1) % values().length];
      }
   }

   private final Type type;
   private final String host;
   private final int port;
   private final String username;
   private final String password;

   public ProxyConfig(Type type, String host, int port, String username, String password) {
      if (host == null || host.trim().isEmpty()) {
         throw new IllegalArgumentException("Proxy host is empty");
      }
      if (port < 1 || port > 65535) {
         throw new IllegalArgumentException("Proxy port out of range: " + port);
      }
      this.type = type;
      this.host = host.trim();
      this.port = port;
      this.username = username == null ? "" : username;
      this.password = password == null ? "" : password;
   }

   public Type getType() {
      return this.type;
   }

   public String getHost() {
      return this.host;
   }

   public int getPort() {
      return this.port;
   }

   public String getUsername() {
      return this.username;
   }

   public String getPassword() {
      return this.password;
   }

   public boolean hasCredentials() {
      return !this.username.isEmpty();
   }

   public String getAddress() {
      return (this.host.indexOf(':') >= 0 ? "[" + this.host + "]" : this.host) + ":" + this.port;
   }

   /** Identifies the exit point for caching IP lookups; credentials matter because some providers rotate by user. */
   String cacheKey() {
      return this.type + "|" + this.host.toLowerCase(Locale.ROOT) + "|" + this.port + "|" + this.username;
   }

   /**
    * Reads the formats proxy providers hand out: {@code host:port}, {@code host:port:user:pass},
    * {@code user:pass@host:port}, each optionally prefixed with {@code socks5://} or {@code http://}.
    * Returns null when the text is not a proxy.
    */
   public static ProxyConfig parse(String text, Type fallbackType) {
      if (text == null) {
         return null;
      }
      String value = text.trim();
      Type type = fallbackType;
      int scheme = value.indexOf("://");
      if (scheme > 0) {
         String prefix = value.substring(0, scheme).toLowerCase(Locale.ROOT);
         if (prefix.startsWith("socks")) {
            type = Type.SOCKS5;
         } else if (prefix.startsWith("http")) {
            type = Type.HTTP;
         } else {
            return null;
         }
         value = value.substring(scheme + 3);
      }
      if (value.endsWith("/")) {
         value = value.substring(0, value.length() - 1);
      }
      if (value.isEmpty() || value.indexOf(' ') >= 0) {
         return null;
      }
      // host:port:user:pass first, so a password containing '@' is not read as user:pass@host.
      String[] colon = value.split(":", 4);
      if (!value.startsWith("[") && colon.length >= 2 && colon[1].matches("\\d{1,5}")) {
         if (colon.length == 3 || colon[0].indexOf('@') >= 0) {
            return null;
         }
         return create(type, colon[0], colon[1], colon.length == 4 ? colon[2] : "", colon.length == 4 ? colon[3] : "");
      }
      String username = "";
      String password = "";
      int at = value.lastIndexOf('@');
      if (at >= 0) {
         String credentials = value.substring(0, at);
         value = value.substring(at + 1);
         int separator = credentials.indexOf(':');
         username = separator < 0 ? credentials : credentials.substring(0, separator);
         password = separator < 0 ? "" : credentials.substring(separator + 1);
      }
      String host;
      String port;
      if (value.startsWith("[")) {
         int close = value.indexOf(']');
         if (close < 0 || close + 1 >= value.length() || value.charAt(close + 1) != ':') {
            return null;
         }
         host = value.substring(1, close);
         port = value.substring(close + 2);
      } else {
         int separator = value.indexOf(':');
         if (separator <= 0) {
            return null;
         }
         host = value.substring(0, separator);
         port = value.substring(separator + 1);
      }
      return create(type, host, port, username, password);
   }

   private static ProxyConfig create(Type type, String host, String port, String username, String password) {
      if (!port.matches("\\d{1,5}")) {
         return null;
      }
      try {
         return new ProxyConfig(type, host, Integer.parseInt(port), username, password);
      } catch (IllegalArgumentException invalid) {
         return null;
      }
   }

   void write(DataOutputStream output) throws IOException {
      output.writeByte(this.type.ordinal());
      output.writeUTF(this.host);
      output.writeInt(this.port);
      output.writeUTF(this.username);
      output.writeUTF(this.password);
   }

   static ProxyConfig read(DataInputStream input) throws IOException {
      int type = input.readUnsignedByte();
      if (type >= Type.values().length) {
         throw new IOException("Unknown proxy type " + type);
      }
      String host = input.readUTF();
      int port = input.readInt();
      String username = input.readUTF();
      String password = input.readUTF();
      try {
         return new ProxyConfig(Type.values()[type], host, port, username, password);
      } catch (IllegalArgumentException invalid) {
         throw new IOException("Invalid proxy in account database", invalid);
      }
   }

   @Override
   public boolean equals(Object other) {
      if (!(other instanceof ProxyConfig)) {
         return false;
      }
      ProxyConfig proxy = (ProxyConfig)other;
      return this.type == proxy.type && this.host.equals(proxy.host) && this.port == proxy.port
         && this.username.equals(proxy.username) && this.password.equals(proxy.password);
   }

   @Override
   public int hashCode() {
      return this.cacheKey().hashCode() * 31 + this.password.hashCode();
   }

   @Override
   public String toString() {
      return this.type.getLabel() + " " + this.getAddress();
   }
}
