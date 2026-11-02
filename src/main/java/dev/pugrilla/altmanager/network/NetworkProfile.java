package dev.pugrilla.altmanager.network;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Per-account network settings: the proxy its server connections use and the public IP it is locked to.
 * Kept outside the account payload, keyed by UUID, so locks are enforced even while a repository is locked.
 */
public final class NetworkProfile {
   public static final NetworkProfile NONE = new NetworkProfile("", null, null);
   private final String username;
   private final String lockedIp;
   private final ProxyConfig proxy;

   public NetworkProfile(String username, String lockedIp, ProxyConfig proxy) {
      this.username = username == null ? "" : username;
      this.lockedIp = lockedIp == null || lockedIp.isEmpty() ? null : lockedIp;
      this.proxy = proxy;
   }

   /** The account name when the profile was last saved, for messages about accounts in locked repositories. */
   public String getUsername() {
      return this.username;
   }

   /** The public IP only this account may join servers from, or null when the account is not IP locked. */
   public String getLockedIp() {
      return this.lockedIp;
   }

   public boolean isIpLocked() {
      return this.lockedIp != null;
   }

   /** The proxy for this account's server connections, or null to connect directly. */
   public ProxyConfig getProxy() {
      return this.proxy;
   }

   public boolean isEmpty() {
      return this.lockedIp == null && this.proxy == null;
   }

   public NetworkProfile withUsername(String name) {
      return new NetworkProfile(name, this.lockedIp, this.proxy);
   }

   public NetworkProfile withLockedIp(String ip) {
      return new NetworkProfile(this.username, ip, this.proxy);
   }

   public NetworkProfile withProxy(ProxyConfig config) {
      return new NetworkProfile(this.username, this.lockedIp, config);
   }

   public void write(DataOutputStream output) throws IOException {
      output.writeUTF(this.username);
      output.writeUTF(this.lockedIp == null ? "" : this.lockedIp);
      output.writeBoolean(this.proxy != null);
      if (this.proxy != null) {
         this.proxy.write(output);
      }
   }

   public static NetworkProfile read(DataInputStream input) throws IOException {
      String name = input.readUTF();
      String ip = input.readUTF();
      ProxyConfig config = input.readBoolean() ? ProxyConfig.read(input) : null;
      return new NetworkProfile(name, ip, config);
   }
}
