package dev.pugrilla.altmanager.auth;

import dev.pugrilla.altmanager.network.HttpRequestException;
import java.io.IOException;
import java.net.CookieHandler;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class CookieLoginRequestTest {
   private static final String PAYLOAD = "[{\"Item2\":{\"Token\":\"unrelated\"},\"Item1\":\"http://xboxlive.com\"},"
      + "{\"Item2\":{\"Token\":\"minecraft-token\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"user-hash\"}]}},"
      + "\"Item1\":\"rp://api.minecraftservices.com/\"}]";

   private static String row(String domain, String subdomains, String path, String expiry, String name, String value) {
      return domain + "\t" + subdomains + "\t" + path + "\tTRUE\t" + expiry + "\t" + name + "\t" + value + "\n";
   }

   private static String tokenRedirect() {
      return "https://www.minecraft.net/en-us/login?accessToken="
         + Base64.getEncoder().withoutPadding().encodeToString(PAYLOAD.getBytes(StandardCharsets.UTF_8)) + "&state=done";
   }

   @Test public void followsCurrentMicrosoftRedirectsWithScopedCookiesAndSetCookieUpdates() throws Exception {
      String exported = row(".live.com", "TRUE", "/", "3784011825", "parent", "live-value")
         + row("login.live.com", "FALSE", "/", "3784011825", "__Host-MSAAUTH", "old-value")
         + row(".login.live.com", "TRUE", "/", "3784011825", "empty", "")
         + row(".login.live.com", "TRUE", "/private", "0", "private", "hidden")
         + row(".live.com", "TRUE", "/", "1", "expired", "expired-value")
         + row(".xboxlive.com", "TRUE", "/", "0", "xbox", "xbox-value");
      FakeConnection sisu = redirect("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize")
         .cookie("sisuState=state-value; Path=/; Secure; HttpOnly");
      FakeConnection online = redirect("https://login.live.com/oauth20_authorize.srf")
         .cookie("onlineState=online-value; Path=/; Secure");
      FakeConnection live = redirect("/continue")
         .cookie("__Host-MSAAUTH=renewed-value; Path=/; Secure; HttpOnly");
      FakeConnection continuation = redirect("https://sisu.xboxlive.com/connect/oauth/XboxLive");
      FakeConnection callback = redirect(tokenRedirect());
      Script script = new Script(sisu, online, live, continuation, callback);
      CookieHandler original = CookieHandler.getDefault();
      assertEquals("XBL3.0 x=user-hash;minecraft-token", new CookieLoginRequest(exported, script::open).send().getXbl());
      assertSame(original, CookieHandler.getDefault());
      assertEquals(5, script.visited.size());
      assertEquals("https://login.live.com/continue", script.visited.get(3).toString());
      assertTrue(sisu.sentCookies().contains("xbox=xbox-value"));
      assertFalse(sisu.sentCookies().contains("live-value"));
      assertFalse(online.sentCookies().contains("live-value"));
      assertTrue(live.sentCookies().contains("parent=live-value"));
      assertTrue(live.sentCookies().contains("__Host-MSAAUTH=old-value"));
      assertTrue(live.sentCookies().contains("empty="));
      assertFalse(live.sentCookies().contains("expired="));
      assertFalse(live.sentCookies().contains("private="));
      assertFalse(live.sentCookies().contains("onlineState="));
      assertTrue(continuation.sentCookies().contains("__Host-MSAAUTH=renewed-value"));
      assertFalse(continuation.sentCookies().contains("old-value"));
      assertTrue(callback.sentCookies().contains("sisuState=state-value"));
      assertFalse(callback.sentCookies().contains("__Host-MSAAUTH="));
      for (FakeConnection connection : script.responses) {
         assertTrue(connection.disconnected);
         assertFalse(connection.getInstanceFollowRedirects());
      }
   }

   @Test public void separateLoginsDoNotShareCookies() throws Exception {
      FakeConnection first = redirect("https://login.live.com/authorize");
      FakeConnection firstLive = redirect(tokenRedirect());
      new CookieLoginRequest(row("login.live.com", "FALSE", "/", "0", "auth", "account-one"),
         new Script(first, firstLive)::open).send();
      FakeConnection second = redirect("https://login.live.com/authorize");
      FakeConnection secondLive = redirect(tokenRedirect());
      new CookieLoginRequest(row("login.live.com", "FALSE", "/", "0", "auth", "account-two"),
         new Script(second, secondLive)::open).send();
      assertTrue(firstLive.sentCookies().contains("account-one"));
      assertTrue(secondLive.sentCookies().contains("account-two"));
      assertFalse(secondLive.sentCookies().contains("account-one"));
   }

   @Test public void untrustedOrInsecureRedirectsAreRejectedBeforeOpeningThem() throws Exception {
      for (String location : Arrays.asList("https://evil.example/?accessToken=secret", "http://login.live.com/",
         "https://login.live.com.evil.example/", "https://user@login.live.com/", "https://login.live.com:8443/")) {
         Script script = new Script(redirect(location));
         assertFailure(CookieLoginRequest.FailureType.INVALID_RESPONSE, new CookieLoginRequest("", script::open));
         assertEquals(1, script.visited.size());
      }
   }

   @Test public void browserPagesRateLimitsAndServiceErrorsStayDistinct() throws Exception {
      for (int status : Arrays.asList(200, 401, 403, 429, 503)) {
         CookieLoginRequest.FailureType expected = status == 429 ? CookieLoginRequest.FailureType.RATE_LIMITED
            : status == 503 ? CookieLoginRequest.FailureType.NETWORK_ERROR : CookieLoginRequest.FailureType.BROWSER_SIGN_IN_REQUIRED;
         assertFailure(expected, new CookieLoginRequest("", new Script(new FakeConnection(status, null))::open));
      }
   }

   @Test public void missingLocationAndRedirectLoopsFailCleanly() throws Exception {
      assertFailure(CookieLoginRequest.FailureType.INVALID_RESPONSE,
         new CookieLoginRequest("", new Script(new FakeConnection(302, null))::open));
      final int[] requests = {0};
      assertFailure(CookieLoginRequest.FailureType.INVALID_RESPONSE, new CookieLoginRequest("", uri -> {
         requests[0]++;
         return redirect("/loop");
      }));
      assertEquals(12, requests[0]);
   }

   @Test public void networkExceptionDoesNotExposeSensitiveUrl() throws Exception {
      assertFailure(CookieLoginRequest.FailureType.NETWORK_ERROR, new CookieLoginRequest("", uri -> {
         throw new IOException("private-cookie-and-code");
      }));
   }

   @Test public void callbackParsesQueryFragmentEncodingAndReorderedJson() throws Exception {
      String standard = Base64.getEncoder().encodeToString(PAYLOAD.getBytes(StandardCharsets.UTF_8));
      String urlSafe = Base64.getUrlEncoder().withoutPadding().encodeToString(PAYLOAD.getBytes(StandardCharsets.UTF_8));
      for (String encoded : Arrays.asList(standard, URLEncoder.encode(standard, "UTF-8"), urlSafe)) {
         for (String delimiter : Arrays.asList("?", "#")) {
            XboxTokenResponse response = XboxTokenResponse.fromRedirect(URI.create("https://www.minecraft.net/en-us/login"
               + delimiter + "state=first&accessToken=" + encoded + "&extra=last"));
            assertEquals("XBL3.0 x=user-hash;minecraft-token", response.getXbl());
         }
      }
   }

   @Test public void invalidCallbacksDoNotExposeTheirContents() throws Exception {
      for (String value : Arrays.asList("private-cookie-and-code", "", Base64.getEncoder().encodeToString("[]".getBytes(StandardCharsets.UTF_8)))) {
         try {
            XboxTokenResponse.fromRedirect(URI.create("https://www.minecraft.net/en-us/login?accessToken=" + value));
            fail("Invalid token accepted");
         } catch (HttpRequestException expected) {
            assertEquals("Cookie login returned no Minecraft Xbox token.", expected.getMessage());
         }
      }
   }

   private static void assertFailure(CookieLoginRequest.FailureType type, CookieLoginRequest request) throws Exception {
      try {
         request.send();
         fail("Expected " + type);
      } catch (CookieLoginRequest.Failure expected) {
         assertEquals(type, expected.getType());
         assertFalse(expected.getMessage().contains("private-cookie-and-code"));
      }
   }

   private static FakeConnection redirect(String location) throws java.net.MalformedURLException {
      return new FakeConnection(302, location);
   }

   private static final class Script {
      final List<FakeConnection> responses;
      final List<URI> visited = new ArrayList<>();

      Script(FakeConnection... responses) {
         this.responses = Arrays.asList(responses);
      }

      HttpURLConnection open(URI uri) {
         visited.add(uri);
         return responses.get(visited.size() - 1);
      }
   }

   private static final class FakeConnection extends HttpURLConnection {
      private final Map<String, List<String>> headers = new LinkedHashMap<>();
      private final int status;
      boolean disconnected;

      FakeConnection(int status, String location) throws java.net.MalformedURLException {
         super(URI.create("https://sisu.xboxlive.com/").toURL());
         this.status = status;
         if (location != null) {
            headers.put("Location", Collections.singletonList(location));
         }
      }

      FakeConnection cookie(String value) {
         headers.put("Set-Cookie", Collections.singletonList(value));
         return this;
      }

      String sentCookies() {
         String value = getRequestProperty("Cookie");
         return value == null ? "" : value;
      }

      @Override public int getResponseCode() { return status; }
      @Override public String getHeaderField(String name) {
         List<String> values = headers.get(name);
         return values == null ? null : values.get(0);
      }
      @Override public Map<String, List<String>> getHeaderFields() { return headers; }
      @Override public void disconnect() { disconnected = true; }
      @Override public boolean usingProxy() { return false; }
      @Override public void connect() { }
   }
}
