package dev.pugrilla.altmanager.account;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class CookieAccountTest {
   @Test public void currentHostCookiesImportAndKeepTheExistingStorageFormat() throws Exception {
      String input = "\uFEFFlogin.live.com\tFALSE\t/\tTRUE\t3784011825\t__Host-MSAAUTHP\tfake\r\n"
         + ".login.live.com\tTRUE\t/\tTRUE\t3784011825\tMSPShared\t\r\n";
      CookieAccount imported = new CookieAccount(input.getBytes(StandardCharsets.UTF_8));
      assertFalse(imported.isEmpty());
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      imported.serialize(new DataOutputStream(bytes));
      String saved = new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())).readUTF();
      assertTrue(saved.contains("MSPShared\t"));
      CookieAccount restored = new CookieAccount("ignored");
      restored.deserialize(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
      assertFalse(restored.isEmpty());
   }

   @Test public void unrelatedOrMalformedFilesAreEmpty() {
      assertTrue(new CookieAccount(".example.com\tTRUE\t/\tTRUE\t0\tname\tvalue").isEmpty());
      assertTrue(new CookieAccount(".live.com\tTRUE\t/\tTRUE\t0").isEmpty());
   }
}
