package dev.pugrilla.altmanager.account;

import dev.pugrilla.altmanager.network.HypixelBanHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class AccountSortModeTest {
   private static AbstractAccount named(String name) {
      return new SessionAccount(name, UUID.randomUUID(), "token");
   }

   @Test public void nameSortIgnoresCase() {
      List<AbstractAccount> accounts = new ArrayList<>();
      accounts.add(named("bravo"));
      accounts.add(named("Alpha"));
      accounts.add(named("charlie"));
      accounts.sort(AccountSortMode.USERNAME_ASCENDING.getComparator());
      assertEquals("Alpha", accounts.get(0).getUsername());
      assertEquals("bravo", accounts.get(1).getUsername());
      accounts.sort(AccountSortMode.USERNAME_DESCENDING.getComparator());
      assertEquals("charlie", accounts.get(0).getUsername());
   }

   @Test public void banSeverityOrdersUnbannedBeforeUncheckedBeforeBanned() {
      long now = 1000000L;
      assertEquals(0, AccountSortMode.banSeverity(HypixelBanHandler.NOT_BANNED, now));
      assertEquals(0, AccountSortMode.banSeverity(now - 1L, now));
      assertEquals(1, AccountSortMode.banSeverity(HypixelBanHandler.UNKNOWN, now));
      assertEquals(2, AccountSortMode.banSeverity(now + 1L, now));
      assertEquals(3, AccountSortMode.banSeverity(HypixelBanHandler.PERMANENT_BAN, now));
   }

   @Test public void sortModesCycleAndKeepStoredOrdinals() {
      assertEquals(AccountSortMode.CREATION_TIME_DESCENDING, AccountSortMode.CREATION_TIME_ASCENDING.next());
      assertEquals(AccountSortMode.CREATION_TIME_ASCENDING, AccountSortMode.BAN_EXPIRY_DESCENDING.next());
      assertEquals(0, AccountSortMode.CREATION_TIME_ASCENDING.ordinal());
      assertEquals(7, AccountSortMode.BAN_EXPIRY_DESCENDING.ordinal());
   }
}
