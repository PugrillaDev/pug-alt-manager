package dev.pugrilla.altmanager.network;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProxyConfigTest {
   private static ProxyConfig parse(String text) {
      return ProxyConfig.parse(text, ProxyConfig.Type.SOCKS5);
   }

   @Test public void readsHostAndPort() {
      ProxyConfig proxy = parse("  1.2.3.4:1080 ");
      assertEquals("1.2.3.4", proxy.getHost());
      assertEquals(1080, proxy.getPort());
      assertFalse(proxy.hasCredentials());
      assertEquals(ProxyConfig.Type.SOCKS5, proxy.getType());
   }

   @Test public void readsProviderColonFormat() {
      ProxyConfig proxy = parse("gate.example.net:7000:user-123:p@ss:word");
      assertEquals("gate.example.net", proxy.getHost());
      assertEquals(7000, proxy.getPort());
      assertEquals("user-123", proxy.getUsername());
      assertEquals("p@ss:word", proxy.getPassword());
   }

   @Test public void readsUrlFormatWithScheme() {
      ProxyConfig proxy = parse("http://user:pass@proxy.example.com:3128/");
      assertEquals(ProxyConfig.Type.HTTP, proxy.getType());
      assertEquals("proxy.example.com", proxy.getHost());
      assertEquals(3128, proxy.getPort());
      assertEquals("user", proxy.getUsername());
      assertEquals("pass", proxy.getPassword());
      assertEquals(ProxyConfig.Type.SOCKS5, parse("socks5h://10.0.0.1:1080").getType());
   }

   @Test public void readsBracketedIpv6() {
      ProxyConfig proxy = parse("[2001:db8::1]:1080");
      assertEquals("2001:db8::1", proxy.getHost());
      assertEquals("[2001:db8::1]:1080", proxy.getAddress());
   }

   @Test public void rejectsTextThatIsNotAProxy() {
      assertNull(parse(""));
      assertNull(parse("hello world"));
      assertNull(parse("example.com"));
      assertNull(parse("example.com:notaport"));
      assertNull(parse("example.com:70000"));
      assertNull(parse("ftp://example.com:21"));
      assertNull(parse("user:pass@example.com:80:extra"));
   }
}
