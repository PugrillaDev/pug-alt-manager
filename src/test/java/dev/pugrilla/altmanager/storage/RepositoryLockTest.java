package dev.pugrilla.altmanager.storage;

import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.account.CredentialsAccount;
import dev.pugrilla.altmanager.account.SessionAccount;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.Test;

import static org.junit.Assert.*;

public class RepositoryLockTest {
   private static final String PASSWORD = "first-password";
   private static final String TOKEN = "sensitive-token";
   private static final String SECRET_PASSWORD = "account-password";

   private static AccountRepository repository(RepositoryEncryption encryption) {
      AccountRepository repository = new AccountRepository("Locked", null, 1L, encryption);
      CredentialsAccount account = new CredentialsAccount("mail@example.com", SECRET_PASSWORD);
      repository.addAccount(account);
      repository.addAccount(new SessionAccount("Other", UUID.randomUUID(), TOKEN));
      return repository;
   }

   private static byte[] write(AccountRepository repository) throws Exception {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      FileStorageManager.writeRepository(repository, new DataOutputStream(bytes), 1);
      return bytes.toByteArray();
   }

   @Test public void lockedRepositoryStillSavesAndUnlocksWithTheSamePassword() throws Exception {
      AccountRepository repository = repository(new RepositoryEncryption(PASSWORD));
      repository.lock();

      assertFalse(repository.getEncryption().isDecrypted());
      byte[] saved = write(repository);
      assertFalse(new String(saved, StandardCharsets.ISO_8859_1).contains(TOKEN));
      assertFalse(new String(saved, StandardCharsets.ISO_8859_1).contains(SECRET_PASSWORD));

      AccountRepository restored = FileStorageManager.readRepository(null, new DataInputStream(new ByteArrayInputStream(saved)), 1);
      assertTrue(restored.getEncryption().tryDecryptWithPassword(PASSWORD));
      for (AbstractAccount account : restored.getAccountList()) {
         account.decryptIfWaitingPassword();
      }
      assertEquals(TOKEN, restored.getAccountList().get(1).getAccessToken());
      assertEquals(SECRET_PASSWORD, ((CredentialsAccount)restored.getAccountList().get(0)).getPassword());

      assertTrue(repository.getEncryption().tryDecryptWithPassword(PASSWORD));
      for (AbstractAccount account : repository.getAccountList()) {
         account.decryptIfWaitingPassword();
      }
      assertFalse(repository.getAccountList().get(0).hasPendingEncryptedData());
   }

   @Test public void lockingAnUnencryptedRepositoryIsANoOp() throws Exception {
      AccountRepository repository = repository(new RepositoryEncryption(false));
      repository.lock();
      assertTrue(repository.getEncryption().isDecrypted());
      assertFalse(repository.getAccountList().get(0).hasPendingEncryptedData());
   }

   @Test public void changingThePasswordReEncryptsAccountsWithTheNewKey() throws Exception {
      AccountRepository repository = repository(new RepositoryEncryption(PASSWORD));
      repository.setEncryption(new RepositoryEncryption("second-password"));
      byte[] saved = write(repository);

      AccountRepository restored = FileStorageManager.readRepository(null, new DataInputStream(new ByteArrayInputStream(saved)), 1);
      assertFalse(restored.getEncryption().tryDecryptWithPassword(PASSWORD));
      assertTrue(restored.getEncryption().tryDecryptWithPassword("second-password"));
      restored.getAccountList().get(1).decryptIfWaitingPassword();
      assertEquals(TOKEN, restored.getAccountList().get(1).getAccessToken());
   }

   @Test public void removingThePasswordStoresAccountsUnencrypted() throws Exception {
      AccountRepository repository = repository(new RepositoryEncryption(PASSWORD));
      repository.setEncryption(new RepositoryEncryption(false));
      byte[] saved = write(repository);
      assertTrue(new String(saved, StandardCharsets.ISO_8859_1).contains(TOKEN));
      AccountRepository restored = FileStorageManager.readRepository(null, new DataInputStream(new ByteArrayInputStream(saved)), 1);
      assertFalse(restored.getEncryption().isEnabled());
      assertEquals(TOKEN, restored.getAccountList().get(1).getAccessToken());
   }

   @Test public void passwordCannotBeChangedWhileLocked() throws Exception {
      AccountRepository repository = repository(new RepositoryEncryption(PASSWORD));
      repository.lock();
      assertThrows(IllegalStateException.class, () -> repository.setEncryption(new RepositoryEncryption(false)));
   }
}
