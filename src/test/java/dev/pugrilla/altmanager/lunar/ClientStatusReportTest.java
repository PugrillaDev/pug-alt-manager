package dev.pugrilla.altmanager.lunar;

import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;

public class ClientStatusReportTest {
   private static final String SAMPLE = "{\"success\":true,\"uuid\":\"55fe87db-0d24-4c07-81da-e99288087e23\",\"clients\":{"
      + "\"lunar\":{\"detected\":true,\"checkedAt\":\"2026-10-15T21:01:50.757Z\",\"source\":\"lunar_subscription\",\"cached\":false,"
      + "\"details\":{\"logoColor\":16777215,\"logoAlwaysShow\":false,\"plusColor\":null,\"badgeId\":null,\"outfitUuid\":\"dcb25540-0327-450e-8c09-ed582d5e08b0\","
      + "\"cosmetics\":[{\"cosmeticId\":9553,\"clothCloak\":true},{\"cosmeticId\":1}],\"radioPlaying\":null},"
      + "\"cache\":{\"policy\":\"adaptive-v2\",\"ttlSeconds\":3600,\"expiresAt\":\"2026-10-15T22:01:50.757Z\"}},"
      + "\"badlion\":{\"detected\":null,\"error\":\"AMBIGUOUS_BADGE\",\"source\":\"badlion_nametag_badge\",\"checkedAt\":\"2026-10-16T01:00:00.000Z\",\"cached\":true,"
      + "\"details\":{\"badges\":[{\"type\":\"BLC_RANK_ICON\",\"id\":4}]}},"
      + "\"essential\":{\"detected\":false,\"checkedAt\":\"2026-10-15T21:01:50.757Z\",\"cached\":true},"
      + "\"labymod\":{\"detected\":null,\"error\":\"STATUS_PRIVATE\"}}}";

   @Test public void parsesDetectionCosmeticsAndBadges() throws Exception {
      ClientStatusReport report = ClientStatusReport.parse(SAMPLE);
      ClientStatusReport.Entry lunar = report.get("lunar");
      assertEquals(Boolean.TRUE, lunar.getDetected());
      assertFalse(lunar.isCached());
      assertEquals(0xFFFFFF, lunar.getLogoColor());
      assertEquals(-1, lunar.getPlusColor());
      assertEquals(-1, lunar.getBadgeId());
      assertEquals(java.util.Arrays.asList(9553, 1), lunar.getCosmeticIds());
      assertTrue(lunar.getCheckedAt() > 0L);
      assertEquals(lunar.getCheckedAt() + 3600000L, lunar.getCacheExpiresAt());

      ClientStatusReport.Entry badlion = report.get("badlion");
      assertNull(badlion.getDetected());
      assertEquals("AMBIGUOUS_BADGE", badlion.getError());
      assertEquals(java.util.Collections.singletonList("BLC_RANK_ICON #4"), badlion.getBadges());
      assertTrue(badlion.isCached());

      assertEquals(Boolean.FALSE, report.get("essential").getDetected());
      assertEquals("STATUS_PRIVATE", report.get("labymod").getError());
      assertTrue(ClientStatusReport.describeError("STATUS_PRIVATE").contains("private"));
   }

   @Test public void missingClientsReadAsPending() throws Exception {
      ClientStatusReport report = ClientStatusReport.parse("{\"success\":true,\"uuid\":\"x\",\"clients\":{\"lunar\":{\"detected\":false}}}");
      assertEquals("LOOKUP_PENDING", report.get("badlion").getError());
      assertNull(report.get("badlion").getDetected());
      assertEquals("Lunar Client", ClientStatusReport.displayName("lunar"));
   }

   @Test public void failuresBecomeReadableErrors() {
      try {
         ClientStatusReport.parse("{\"success\":false,\"error\":\"UPSTREAM_UNAVAILABLE\"}");
         fail();
      } catch (IOException expected) {
         assertTrue(expected.getMessage().contains("UPSTREAM_UNAVAILABLE"));
      }
      try {
         ClientStatusReport.parse("<html>");
         fail();
      } catch (IOException expected) {
         assertTrue(expected.getMessage().contains("not JSON"));
      }
   }
}
