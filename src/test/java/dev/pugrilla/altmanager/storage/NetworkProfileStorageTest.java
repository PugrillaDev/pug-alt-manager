package dev.pugrilla.altmanager.storage;

import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.account.SessionAccount;
import dev.pugrilla.altmanager.network.NetworkProfile;
import dev.pugrilla.altmanager.network.ProxyConfig;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.UUID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class NetworkProfileStorageTest {
   @Rule public TemporaryFolder temporary = new TemporaryFolder();

   private static SessionAccount account(FileStorageManager storage, String name) {
      AccountRepository repository = new AccountRepository("Main", null, System.currentTimeMillis(), new RepositoryEncryption(false));
      storage.createRepository(repository);
      SessionAccount account = new SessionAccount(name, UUID.randomUUID(), "token");
      repository.addAccount(account);
      return account;
   }

   @Test public void proxyAndLockSurviveRestart() throws Exception {
      File directory = temporary.newFolder();
      FileStorageManager original = new FileStorageManager(null, directory, false);
      SessionAccount main = account(original, "MainAccount");
      ProxyConfig proxy = new ProxyConfig(ProxyConfig.Type.HTTP, "proxy.example.com", 8080, "user", "secret");
      original.setNetworkProfile(main, NetworkProfile.NONE.withProxy(proxy).withLockedIp("203.0.113.7"));
      original.save();

      FileStorageManager restored = new FileStorageManager(null, directory, false);
      NetworkProfile profile = restored.getNetworkProfile(main.getUuid());
      assertEquals(proxy, profile.getProxy());
      assertEquals("203.0.113.7", profile.getLockedIp());
      assertEquals("MainAccount", profile.getUsername());
      assertEquals(1, restored.getIpLocks().size());
   }

   @Test public void deletedAccountsDropTheirLock() throws Exception {
      File directory = temporary.newFolder();
      FileStorageManager original = new FileStorageManager(null, directory, false);
      SessionAccount gone = account(original, "Gone");
      original.setNetworkProfile(gone, NetworkProfile.NONE.withLockedIp("203.0.113.8"));
      assertEquals(1, original.getIpLocks().size());
      gone.getRepository().deleteAccount(gone);
      assertTrue("a deleted account must not keep its IP reserved", original.getIpLocks().isEmpty());
      original.save();
      assertTrue(new FileStorageManager(null, directory, false).getNetworkProfile(gone.getUuid()).isEmpty());
   }

   @Test public void clearingBothSettingsRemovesTheProfile() throws Exception {
      FileStorageManager storage = new FileStorageManager(null, temporary.newFolder(), false);
      SessionAccount main = account(storage, "Main");
      storage.setNetworkProfile(main, NetworkProfile.NONE.withLockedIp("203.0.113.9"));
      storage.setNetworkProfile(main, storage.getNetworkProfile(main.getUuid()).withLockedIp(null));
      assertSame(NetworkProfile.NONE, storage.getNetworkProfile(main.getUuid()));
   }

   @Test public void storageFromBeforeNetworkProfilesStillLoads() throws Exception {
      File directory = temporary.newFolder();
      FileStorageManager original = new FileStorageManager(null, directory, false);
      original.setAutoRefreshSession(false);
      original.save();
      File database = new File(directory, "accounts.dat");
      byte[] current = Files.readAllBytes(database.toPath());
      Files.write(database.toPath(), Arrays.copyOf(current, current.length - 8));
      FileStorageManager restored = new FileStorageManager(null, directory, false);
      assertFalse(restored.isAutoRefreshSession());
      assertTrue(restored.getIpLocks().isEmpty());
   }
}
