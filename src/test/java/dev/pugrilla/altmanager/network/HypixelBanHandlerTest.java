package dev.pugrilla.altmanager.network;

import org.junit.Test;
import static org.junit.Assert.*;

public class HypixelBanHandlerTest {
   @Test public void parsesHypixelDurationText() {
      assertEquals(29L * 86400000L + 23L * 3600000L + 59L * 60000L + 59000L, HypixelBanHandler.parseBanDuration("29d 23h 59m 59s"));
      assertEquals(90000L, HypixelBanHandler.parseBanDuration(" 1m 30s "));
   }

   @Test public void rejectsMalformedDurations() {
      assertThrows(RuntimeException.class, () -> HypixelBanHandler.parseBanDuration("0h 0m 0s"));
      assertThrows(RuntimeException.class, () -> HypixelBanHandler.parseBanDuration("soon"));
      assertThrows(RuntimeException.class, () -> HypixelBanHandler.parseBanDuration("-5d"));
   }
}
