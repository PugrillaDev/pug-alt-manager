package dev.pugrilla.altmanager.network;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.Test;
import static org.junit.Assert.*;

public class IpLockPolicyTest {
   private static final UUID MAIN = UUID.randomUUID();
   private static final UUID ALT = UUID.randomUUID();
   private static final String HOME = "198.51.100.10";
   private static final String PROXY = "203.0.113.20";

   private static Map<UUID, NetworkProfile> mainLockedHome() {
      Map<UUID, NetworkProfile> locks = new HashMap<>();
      locks.put(MAIN, new NetworkProfile("Main", HOME, null));
      return locks;
   }

   @Test public void lockedAccountJoinsFromItsIp() {
      assertNull(IpLockPolicy.check(MAIN, "Main", mainLockedHome(), HOME));
   }

   @Test public void otherAccountsCannotJoinFromALockedIp() {
      String reason = IpLockPolicy.check(ALT, "Alt", mainLockedHome(), HOME);
      assertNotNull(reason);
      assertTrue(reason, reason.contains("locked to Main"));
   }

   @Test public void accountsOutsideTheManagerCannotJoinFromALockedIp() {
      assertNotNull(IpLockPolicy.check(null, "LauncherAccount", mainLockedHome(), HOME));
   }

   @Test public void otherAccountsMayJoinFromOtherIps() {
      assertNull(IpLockPolicy.check(ALT, "Alt", mainLockedHome(), PROXY));
   }

   @Test public void lockedAccountCannotJoinFromAnotherIp() {
      String reason = IpLockPolicy.check(MAIN, "Main", mainLockedHome(), PROXY);
      assertNotNull("the locked account would otherwise share the other IP", reason);
      assertTrue(reason, reason.contains("different IP"));
   }

   @Test public void messagesNeverShowAnIp() {
      for (String reason : new String[]{
         IpLockPolicy.check(MAIN, "Main", mainLockedHome(), PROXY),
         IpLockPolicy.check(ALT, "Alt", mainLockedHome(), HOME)}) {
         assertFalse(reason, reason.contains(HOME) || reason.contains(PROXY));
      }
   }

   @Test public void holderIgnoresTheAskingAccount() {
      assertNull(IpLockPolicy.holderOf(mainLockedHome(), HOME, MAIN));
      assertEquals(MAIN, IpLockPolicy.holderOf(mainLockedHome(), HOME, ALT));
      assertNull(IpLockPolicy.holderOf(mainLockedHome(), PROXY, ALT));
   }
}
