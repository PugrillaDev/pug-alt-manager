package dev.pugrilla.altmanager.util;

import org.junit.Test;
import static org.junit.Assert.*;

public class FormattingTest {
   @Test public void shortDurationsUseTheTwoLargestUnits() {
      assertEquals("0s", AltManagerUtils.formatDurationShort(0L));
      assertEquals("45s", AltManagerUtils.formatDurationShort(45000L));
      assertEquals("3m", AltManagerUtils.formatDurationShort(3L * 60000L + 20000L));
      assertEquals("2h 5m", AltManagerUtils.formatDurationShort(2L * 3600000L + 5L * 60000L));
      assertEquals("29d 23h", AltManagerUtils.formatDurationShort(29L * 86400000L + 23L * 3600000L + 59L * 60000L));
   }

   @Test public void relativeTimeRollsOverAtExactUnitBoundaries() {
      long now = System.currentTimeMillis();
      assertEquals("1 minute ago", AltManagerUtils.formatRelativeTime(now - 60000L, " ago"));
      assertEquals("59 seconds ago", AltManagerUtils.formatRelativeTime(now - 59000L, " ago"));
      assertEquals("1 hour ago", AltManagerUtils.formatRelativeTime(now - 3600000L, " ago"));
      assertEquals("1 day ago", AltManagerUtils.formatRelativeTime(now - 86400000L, " ago"));
   }
}
