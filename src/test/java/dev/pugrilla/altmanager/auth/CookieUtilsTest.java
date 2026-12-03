package dev.pugrilla.altmanager.auth;

import org.junit.Test;
import static org.junit.Assert.*;

public class CookieUtilsTest {
   @Test public void shortMalformedRowsDoNotCrash() {
      assertTrue(CookieUtils.parseCookieHeader(".live.com\tTRUE\t/\tTRUE\t0").isEmpty());
   }
   @Test public void httpOnlyAndWindowsLinesAreSupported() {
      assertEquals(2, CookieUtils.parseCookieHeader("#HttpOnly_.login.live.com\tTRUE\t/\tTRUE\t0\tname\tvalue\r\n.live.com\tTRUE\t/\tTRUE\t0\tother\t\r\n").size());
   }
   @Test public void similarlyNamedDomainsAreRejected() {
      assertFalse(CookieUtils.isLiveDomain("evillive.com"));
      assertFalse(CookieUtils.isLiveDomain("live.com.example.com"));
      assertTrue(CookieUtils.isLiveDomain("login.live.com"));
   }

   @Test public void bomHttpOnlyEmptyValuesAndOldMacLinesSurviveNormalization() {
      String input = "\uFEFF# Netscape HTTP Cookie File\r"
         + "#HttpOnly_login.live.com\tFALSE\t/\tTRUE\t3784011825\t__Host-MSAAUTH\tfake\r"
         + ".login.live.com\tTRUE\t/\tTRUE\t0\tempty\t\r";
      assertEquals(2, CookieUtils.parseCookieHeader(CookieUtils.normalizeCookieFile(input)).size());
      assertEquals("", CookieUtils.parseCookieHeader(input).get(1).getValue());
   }

   @Test public void onlyMicrosoftLoginDomainsAreRetained() {
      String fields = "\tTRUE\t/\tTRUE\t0\tname\tvalue\n";
      String normalized = CookieUtils.normalizeCookieFile(".live.com" + fields + ".xboxlive.com" + fields
         + ".microsoftonline.com" + fields + "live.com.example.com" + fields + ".unrelated.example" + fields);
      assertEquals(3, CookieUtils.loginCookieRows(normalized).size());
      assertFalse(normalized.contains("example"));
   }
}
