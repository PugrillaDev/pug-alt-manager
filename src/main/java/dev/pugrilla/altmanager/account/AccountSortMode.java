package dev.pugrilla.altmanager.account;

import java.util.Comparator;

public enum AccountSortMode {
   CREATION_TIME_ASCENDING("Oldest first", Comparator.comparingLong(AbstractAccount::getCreationTime)),
   CREATION_TIME_DESCENDING("Newest first", CREATION_TIME_ASCENDING.getComparator().reversed()),
   LAST_USED_ASCENDING("Least recent", Comparator.comparingLong(AbstractAccount::getLastUsed)),
   LAST_USED_DESCENDING("Most recent", LAST_USED_ASCENDING.getComparator().reversed()),
   USERNAME_ASCENDING("Name A-Z", Comparator.comparing(AbstractAccount::getUsername, String.CASE_INSENSITIVE_ORDER)),
   USERNAME_DESCENDING("Name Z-A", USERNAME_ASCENDING.getComparator().reversed()),
   BAN_EXPIRY_ASCENDING("Unbanned first", Comparator.<AbstractAccount>comparingInt(AccountSortMode::banSeverityOf).thenComparingLong(AbstractAccount::getBanExpiry)),
   BAN_EXPIRY_DESCENDING("Banned first", BAN_EXPIRY_ASCENDING.getComparator().reversed());

   private final String displayName;
   private final Comparator<AbstractAccount> comparator;

   AccountSortMode(String displayName, Comparator<AbstractAccount> comparator) {
      this.displayName = displayName;
      this.comparator = comparator;
   }

   /** Orders ban states from best to worst: unbanned, unchecked, temporarily banned, permanently banned. */
   static int banSeverityOf(AbstractAccount account) {
      return banSeverity(account.getBanExpiry(), System.currentTimeMillis());
   }

   public static int banSeverity(long banExpiry, long now) {
      if (banExpiry == -2L) {
         return 3;
      }
      if (banExpiry > 0L && banExpiry > now) {
         return 2;
      }
      return banExpiry == 0L ? 1 : 0;
   }

   public AccountSortMode next() {
      return values()[(this.ordinal() + 1) % values().length];
   }

   public String getName() {
      return this.displayName;
   }

   public Comparator<AbstractAccount> getComparator() {
      return this.comparator;
   }
}
