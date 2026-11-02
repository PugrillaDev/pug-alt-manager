package dev.pugrilla.altmanager.gui;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.network.HypixelBanHandler;
import dev.pugrilla.altmanager.network.NetworkProfile;
import dev.pugrilla.altmanager.util.AltManagerUtils;

import java.util.ArrayList;
import java.util.List;

/** Label and value pairs describing an account, shared by the details panel and the account screen. */
final class AccountFacts {
   static final class Fact {
      final String label;
      final String value;
      final int color;
      final boolean secret;

      Fact(String label, String value, int color) {
         this(label, value, color, false);
      }

      /** A secret fact, such as an IP, stays blurred until clicked. */
      Fact(String label, String value, int color, boolean secret) {
         this.label = label;
         this.value = value;
         this.color = color;
         this.secret = secret;
      }
   }

   private AccountFacts() {
   }

   static List<Fact> of(AbstractAccount account) {
      long now = System.currentTimeMillis();
      List<Fact> facts = new ArrayList<>(7);
      facts.add(new Fact("Type", account.getAccountType().getName(), Ui.TEXT));

      long expiry = account.getSessionExpiry();
      if (account.getAccessToken() == null || account.getAccessToken().isEmpty()) {
         facts.add(new Fact("Session", "no token", Ui.DANGER));
      } else if (expiry == -1L) {
         facts.add(new Fact("Session", "expiry unknown", Ui.MUTED));
      } else if (expiry <= now) {
         facts.add(new Fact("Session", account.isRefreshable() ? "refreshes on login" : "expired", account.isRefreshable() ? Ui.WARNING : Ui.DANGER));
      } else {
         facts.add(new Fact("Session", "valid " + AltManagerUtils.formatDurationShort(expiry - now), Ui.SUCCESS));
      }

      long ban = account.getBanExpiry();
      if (ban == HypixelBanHandler.PERMANENT_BAN) {
         facts.add(new Fact("Hypixel", "permanently banned", Ui.DANGER));
      } else if (ban > 0L && now < ban) {
         facts.add(new Fact("Hypixel", "banned " + AltManagerUtils.formatDurationShort(ban - now), Ui.DANGER));
      } else if (ban == HypixelBanHandler.UNKNOWN) {
         facts.add(new Fact("Hypixel", "not checked", Ui.MUTED));
      } else {
         facts.add(new Fact("Hypixel", "not banned", Ui.SUCCESS));
      }

      NetworkProfile network = account.getNetworkProfile();
      facts.add(network.getProxy() == null
         ? new Fact("Proxy", "direct", Ui.MUTED)
         : new Fact("Proxy", network.getProxy().getAddress(), Ui.INFO, true));
      facts.add(network.isIpLocked() ? new Fact("IP lock", network.getLockedIp(), Ui.ACCENT, true) : new Fact("IP lock", "off", Ui.MUTED));

      facts.add(new Fact("Last used", account.getLastUsed() == 0L ? "never" : AltManagerUtils.formatRelativeTime(account.getLastUsed(), " ago"), Ui.TEXT));
      facts.add(new Fact("Added", AltManagerUtils.formatRelativeTime(account.getCreationTime(), " ago"), Ui.TEXT));
      return facts;
   }

   /** Draws facts as label/value rows like the click GUI's setting rows; returns the y after the last row. */
   static float draw(List<Fact> facts, float left, float right, float y) {
      for (Fact fact : facts) {
         Ui.text(fact.label, left, y, Ui.DIM);
         float labelWidth = Ui.width(fact.label) + 10;
         String value = Ui.fit(fact.value, right - left - labelWidth);
         if (fact.secret) {
            SecretText.drawRight(value, right, y, fact.color);
         } else {
            Ui.textRight(value, right, y, fact.color);
         }
         y += 13;
      }
      return y;
   }
}
