package dev.pugrilla.altmanager.network;

import java.util.Map;
import java.util.UUID;

/**
 * Decides whether an account may join a server from an IP. A locked IP belongs to one account: no other account
 * may join from it, and the locked account itself may join only from it, so it never shares an IP either way.
 * Messages never contain an IP: they show on the disconnect screen, where they cannot be hidden from a stream.
 */
public final class IpLockPolicy {
   private IpLockPolicy() {
   }

   /**
    * Returns why the connection must be stopped, or null when it may go ahead.
    *
    * @param account the joining account's UUID, or null when the session is not a known account
    * @param name the joining account's name
    * @param locks every IP-locked account, keyed by UUID
    * @param ip the public IP the server would see
    */
   public static String check(UUID account, String name, Map<UUID, NetworkProfile> locks, String ip) {
      NetworkProfile own = account == null ? null : locks.get(account);
      if (own != null && own.isIpLocked() && !own.getLockedIp().equals(ip)) {
         return name + " is IP locked to a different IP than the one this connection would come from."
            + " Join from its locked IP, set its proxy, or unlock it in the alt manager.";
      }
      for (Map.Entry<UUID, NetworkProfile> lock : locks.entrySet()) {
         if (!lock.getKey().equals(account) && ip.equals(lock.getValue().getLockedIp())) {
            String holder = lock.getValue().getUsername().isEmpty() ? "another account" : lock.getValue().getUsername();
            return "This IP is locked to " + holder + ". Switch to " + holder + ", or give " + name
               + " a proxy in the alt manager.";
         }
      }
      return null;
   }

   /** The account other than {@code except} that holds a lock on {@code ip}, or null. */
   public static UUID holderOf(Map<UUID, NetworkProfile> locks, String ip, UUID except) {
      for (Map.Entry<UUID, NetworkProfile> lock : locks.entrySet()) {
         if (!lock.getKey().equals(except) && ip.equals(lock.getValue().getLockedIp())) {
            return lock.getKey();
         }
      }
      return null;
   }
}
