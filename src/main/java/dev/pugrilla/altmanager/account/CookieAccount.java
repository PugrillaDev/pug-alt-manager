package dev.pugrilla.altmanager.account;

import dev.pugrilla.altmanager.auth.CookieLoginRequest;
import dev.pugrilla.altmanager.auth.CookieUtils;
import dev.pugrilla.altmanager.auth.MinecraftLoginRequest;
import dev.pugrilla.altmanager.auth.MinecraftLoginResponse;
import dev.pugrilla.altmanager.auth.MinecraftOwnershipRequest;
import dev.pugrilla.altmanager.auth.MinecraftOwnershipResponse;
import dev.pugrilla.altmanager.auth.MinecraftProfileRequest;
import dev.pugrilla.altmanager.auth.MinecraftProfileResponse;
import dev.pugrilla.altmanager.auth.NoMinecraftProfileException;
import dev.pugrilla.altmanager.auth.XboxTokenResponse;
import dev.pugrilla.altmanager.network.HttpRequestException;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.util.Session;
public final class CookieAccount extends AbstractAccount {
   private String cookieHeader;

   public CookieAccount(String s, UUID uuid, String s1) {
      super(AccountType.COOKIE, s, uuid, s1);
   }

   public CookieAccount(String s) {
      this("UninitAcc", AbstractAccount.NIL_UUID, "");
      this.cookieHeader = CookieUtils.normalizeCookieFile(s);
   }

   public CookieAccount(byte[] abyte) {
      this(new String(abyte, StandardCharsets.UTF_8));
   }

   public boolean isEmpty() {
      return this.cookieHeader.isEmpty();
   }

   @Override
   protected LoginResult loginImpl() {
      if (this.isEmpty()) {
         return new LoginResult(LoginResponseType.CORRUPT_DATA);
      }

      try {
         XboxTokenResponse XboxTokenResponse = new CookieLoginRequest(this.cookieHeader).send();
         String s1 = XboxTokenResponse.getXbl();
         MinecraftLoginResponse MinecraftLoginResponse = new MinecraftLoginRequest(s1).send();
         String s2 = MinecraftLoginResponse.accessToken;
         if (s2 == null) {
            return new LoginResult(LoginResponseType.VALID_RATE_LIMITED);
         }

         try {
            MinecraftProfileResponse MinecraftProfileResponse = new MinecraftProfileRequest(s2).send();
            return new LoginResult(new Session(MinecraftProfileResponse.name, MinecraftProfileResponse.id, s2, "mojang"), LoginResponseType.SUCCESS);
         } catch (NoMinecraftProfileException NoMinecraftProfileException) {
            MinecraftOwnershipResponse MinecraftOwnershipResponse = new MinecraftOwnershipRequest(s2).send();
            return MinecraftOwnershipResponse.isOwned()
               ? new LoginResult(new Session(null, null, s2, "mojang"), LoginResponseType.NO_MINECRAFT_PROFILE)
               : new LoginResult(new Session(null, null, s2, "mojang"), LoginResponseType.DOES_NOT_OWN_MINECRAFT);
         }
      } catch (CookieLoginRequest.Failure failure) {
         switch (failure.getType()) {
            case RATE_LIMITED:
               return new LoginResult(LoginResponseType.RATE_LIMITED);
            case NETWORK_ERROR:
               return new LoginResult(LoginResponseType.NETWORK_ERROR);
            case BROWSER_SIGN_IN_REQUIRED:
               return new LoginResult(LoginResponseType.BROWSER_SIGN_IN_REQUIRED);
            default:
               return new LoginResult(LoginResponseType.INVALID_ACCOUNT);
         }
      } catch (HttpRequestException failure) {
         return new LoginResult(LoginResponseType.INVALID_ACCOUNT);
      }
   }

   @Override
   protected void deserialize(DataInputStream datainputstream) throws IOException {
      this.cookieHeader = datainputstream.readUTF();
   }

   @Override
   protected void serialize(DataOutputStream dataoutputstream) throws IOException {
      dataoutputstream.writeUTF(this.cookieHeader);
   }
}
