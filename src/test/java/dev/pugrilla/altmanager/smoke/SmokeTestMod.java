package dev.pugrilla.altmanager.smoke;

import dev.pugrilla.altmanager.AltManager;
import dev.pugrilla.altmanager.account.AbstractAccount;
import dev.pugrilla.altmanager.account.AccountRepository;
import dev.pugrilla.altmanager.account.AccountType;
import dev.pugrilla.altmanager.account.SessionAccount;
import dev.pugrilla.altmanager.gui.AddAccountScreen;
import dev.pugrilla.altmanager.gui.AltManagerScreen;
import dev.pugrilla.altmanager.gui.CapesScreen;
import dev.pugrilla.altmanager.gui.CreateRepositoryScreen;
import dev.pugrilla.altmanager.gui.ManageRepositoryScreen;
import dev.pugrilla.altmanager.gui.PreferencesScreen;
import dev.pugrilla.altmanager.gui.ProxyScreen;
import dev.pugrilla.altmanager.gui.SelectRepositoryScreen;
import dev.pugrilla.altmanager.gui.SkinCustomizationScreen;
import dev.pugrilla.altmanager.gui.ViewAccountScreen;
import dev.pugrilla.altmanager.client.MinecraftReflection;
import dev.pugrilla.altmanager.core.ConnectionTransformer;
import dev.pugrilla.altmanager.network.HypixelBanHandler;
import dev.pugrilla.altmanager.network.NetworkProfile;
import dev.pugrilla.altmanager.network.ProxyConfig;
import dev.pugrilla.altmanager.storage.FileStorageManager;
import dev.pugrilla.altmanager.storage.RepositoryEncryption;

import java.io.DataInputStream;
import java.io.File;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.Session;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/**
 * Test-only companion mod. With {@code gradlew runClient -PsmokeTest} it seeds fixture accounts in an isolated
 * storage directory, walks through every screen of the manager while the real renderer draws them, and shuts the
 * client down. Any exception on the client thread crashes the run, which is the failure signal.
 */
@Mod(modid = SmokeTestMod.MOD_ID, version = "1", name = "Pug Alt Manager Smoke Test")
public final class SmokeTestMod {
   public static final String MOD_ID = "pugaltmanagersmoke";
   private static final Logger LOGGER = LogManager.getLogger("PugAltManagerSmoke");
   private static final int DRAWS_PER_STEP = 15;
   private final List<Runnable> steps = new ArrayList<>();
   private AltManager manager;
   private AccountRepository plain;
   private AccountRepository vault;
   private AbstractAccount alpha;
   private AbstractAccount bravo;
   private AbstractAccount charlie;
   private boolean started;
   private int step;
   private int drawsSinceStep;
   private int ticksSinceStep;

   @Mod.EventHandler
   public void init(FMLInitializationEvent event) {
      if (Boolean.getBoolean("pugaltmanager.smoke")) {
         MinecraftForge.EVENT_BUS.register(this);
         LOGGER.info("Smoke test armed");
      }
   }

   @SubscribeEvent
   public void onDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
      if (this.started) {
         this.drawsSinceStep++;
      }
   }

   @SubscribeEvent
   public void onTick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
         return;
      }
      Minecraft minecraft = Minecraft.getMinecraft();
      if (!this.started) {
         if (minecraft.currentScreen instanceof GuiMainMenu) {
            this.started = true;
            this.setUp();
         }
         return;
      }
      this.ticksSinceStep++;
      if (this.drawsSinceStep < DRAWS_PER_STEP || this.ticksSinceStep < 20) {
         if (this.ticksSinceStep > 600) {
            throw new IllegalStateException("Smoke step " + this.step + " never finished drawing");
         }
         return;
      }
      String shots = System.getProperty("pugaltmanager.smoke.shots");
      if (shots != null && this.step > 0) {
         new File(shots, "screenshots").mkdirs();
         ScreenShotHelper.saveScreenshot(new File(shots), String.format("step-%02d.png", this.step), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer());
      }
      if (this.step >= this.steps.size()) {
         LOGGER.info("SMOKE TEST PASSED ({} steps)", this.steps.size());
         minecraft.shutdown();
         return;
      }
      LOGGER.info("Smoke step {} / {}", this.step + 1, this.steps.size());
      this.steps.get(this.step++).run();
      this.drawsSinceStep = 0;
      this.ticksSinceStep = 0;
   }

   private static String jwt(long expirySeconds) {
      return "header." + Base64.getUrlEncoder().withoutPadding().encodeToString(
         ("{\"exp\":" + expirySeconds + "}").getBytes(StandardCharsets.UTF_8)) + ".signature";
   }

   private void setUp() {
      this.manager = (AltManager)Loader.instance().getIndexedModList().get(AltManager.MOD_ID).getMod();
      FileStorageManager storage = this.manager.getStorageManager();
      storage.deleteAllRepositories();
      long now = System.currentTimeMillis();
      this.plain = new AccountRepository("Smoke", this.manager, now, new RepositoryEncryption(false));
      this.alpha = new SessionAccount("SmokeAlpha", UUID.randomUUID(), jwt(now / 1000L + 3600L));
      this.bravo = new SessionAccount("smokeBravo", UUID.randomUUID(), jwt(now / 1000L - 3600L));
      this.charlie = new SessionAccount("SmokeCharlie", UUID.randomUUID(), "opaque-token");
      this.plain.addAccount(this.alpha);
      this.plain.addAccount(this.bravo);
      this.plain.addAccount(this.charlie);
      this.bravo.setLastUsed(now - 7200000L);
      this.vault = new AccountRepository("Vault", this.manager, now, new RepositoryEncryption("smoke-password"));
      this.vault.addAccount(new SessionAccount("VaultUser", UUID.randomUUID(), jwt(now / 1000L + 60L)));
      storage.createRepository(this.plain);
      storage.createRepository(this.vault);
      storage.setSelectedRepository(this.plain);
      storage.setBanExpiry(this.alpha.getUuid(), HypixelBanHandler.NOT_BANNED);
      storage.setBanExpiry(this.bravo.getUuid(), now + 86400000L);
      storage.setBanExpiry(this.charlie.getUuid(), HypixelBanHandler.PERMANENT_BAN);
      storage.setNetworkProfile(this.alpha, NetworkProfile.NONE
         .withProxy(new ProxyConfig(ProxyConfig.Type.SOCKS5, "proxy.example.com", 1080, "smoke", "secret"))
         .withLockedIp("203.0.113.7"));
      AltManagerScreen main = this.manager.getMainScreen();
      Minecraft minecraft = Minecraft.getMinecraft();

      this.steps.add(() -> {
         main.prepareOpen();
         minecraft.displayGuiScreen(main);
      });
      this.steps.add(() -> {
         this.plain.setSelectedAccount(this.bravo);
         main.getMultiSelectionAccounts().add(this.alpha);
         main.getMultiSelectionAccounts().add(this.charlie);
      });
      this.steps.add(() -> {
         main.getMultiSelectionAccounts().clear();
         storage.setSearchTerm("smoke");
         main.invalidateAllViewingLists();
      });
      this.steps.add(() -> {
         storage.setSearchTerm("");
         main.invalidateAllViewingLists();
         key(main, Keyboard.KEY_DOWN);
         key(main, Keyboard.KEY_DOWN);
         key(main, Keyboard.KEY_UP);
      });
      this.steps.add(() -> main.openChild(new ViewAccountScreen(this.manager, main, this.alpha)));
      this.steps.add(() -> clickSecret(minecraft.currentScreen, "203.0.113.7"));
      this.steps.add(() -> main.openChild(new ViewAccountScreen(this.manager, main, this.bravo)));
      this.steps.add(() -> main.openChild(new ProxyScreen(this.manager, main, this.alpha)));
      this.steps.add(() -> main.openChild(new ProxyScreen(this.manager, main, this.charlie)));
      this.steps.add(() -> this.checkProxyRouting(minecraft, storage));
      this.steps.add(() -> main.openChild(new SkinCustomizationScreen(main, this.charlie, this.manager)));
      this.steps.add(() -> main.openChild(new CapesScreen(this.manager, main, this.charlie)));
      for (AccountType type : AccountType.values()) {
         this.steps.add(() -> {
            storage.setSelectedAddAccountType(type);
            main.openChild(new AddAccountScreen(this.manager, main, this.plain));
         });
      }
      this.steps.add(() -> main.openChild(new CreateRepositoryScreen(main, this.manager)));
      this.steps.add(() -> main.openChild(new ManageRepositoryScreen(main, this.manager, this.plain)));
      this.steps.add(() -> main.openChild(new SelectRepositoryScreen(main, this.manager, null)));
      this.steps.add(() -> main.openChild(new SelectRepositoryScreen(main, this.manager, "Move 2 accounts to", target -> { })));
      this.steps.add(() -> main.openChild(new PreferencesScreen(this.manager, main)));
      this.steps.add(() -> {
         storage.setSelectedRepository(this.vault);
         try {
            this.vault.lock();
         } catch (Exception failure) {
            throw new IllegalStateException(failure);
         }
         main.openChild(main);
      });
      this.steps.add(() -> {
         if (!this.vault.getEncryption().tryDecryptWithPassword("smoke-password")) {
            throw new IllegalStateException("Vault did not unlock with its password");
         }
         try {
            for (AbstractAccount account : this.vault.getAccountList()) {
               account.decryptIfWaitingPassword();
            }
         } catch (Exception failure) {
            throw new IllegalStateException(failure);
         }
         this.vault.invalidateViewingAccountList();
         main.openChild(new ManageRepositoryScreen(main, this.manager, this.vault));
      });
      this.steps.add(() -> {
         this.vault.setEncryption(new RepositoryEncryption("second-password"));
         try {
            storage.save();
         } catch (Exception failure) {
            throw new IllegalStateException(failure);
         }
         main.openChild(main);
      });
      this.steps.add(() -> {
         storage.deleteAllRepositories();
         try {
            storage.save();
         } catch (Exception failure) {
            throw new IllegalStateException(failure);
         }
         minecraft.displayGuiScreen(new GuiMainMenu());
      });
   }

   /**
    * Joins a made-up public address through a local SOCKS5 proxy with the real NetworkManager: proves the coremod
    * routes vanilla connections and that the proxied channel carries Minecraft packets.
    */
   private void checkProxyRouting(Minecraft minecraft, FileStorageManager storage) {
      NetworkManager.class.getName();
      if (ConnectionTransformer.getRewrittenCalls() != 1) {
         throw new IllegalStateException("The coremod did not route NetworkManager's connect call");
      }
      Session previous = minecraft.getSession();
      // With no IP locks the router skips the public IP lookup, so the fake proxy sees only the join.
      NetworkProfile alphaNetwork = storage.getNetworkProfile(this.alpha.getUuid());
      storage.setNetworkProfile(this.alpha, alphaNetwork.withLockedIp(null));
      SessionAccount joiner = new SessionAccount("SmokeProxy", UUID.randomUUID(), "token");
      this.plain.addAccount(joiner);
      NetworkManager connection = null;
      try (ServerSocket proxy = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
         CompletableFuture<String> seen = new CompletableFuture<>();
         Thread fake = new Thread(() -> {
            try (Socket client = proxy.accept()) {
               DataInputStream in = new DataInputStream(client.getInputStream());
               OutputStream out = client.getOutputStream();
               in.readFully(new byte[3]);
               out.write(new byte[]{5, 0});
               byte[] request = new byte[10];
               in.readFully(request);
               String target = (request[4] & 0xFF) + "." + (request[5] & 0xFF) + "." + (request[6] & 0xFF) + "." + (request[7] & 0xFF)
                  + ":" + ((request[8] & 0xFF) << 8 | request[9] & 0xFF);
               out.write(new byte[]{5, 0, 0, 1, 0, 0, 0, 0, 0, 0});
               out.flush();
               in.readUnsignedByte();
               seen.complete(target + " packet " + in.readUnsignedByte());
            } catch (Exception failure) {
               seen.completeExceptionally(failure);
            }
         }, "Smoke SOCKS5");
         fake.setDaemon(true);
         fake.start();
         storage.setNetworkProfile(joiner, NetworkProfile.NONE.withProxy(new ProxyConfig(ProxyConfig.Type.SOCKS5, "127.0.0.1", proxy.getLocalPort(), "", "")));
         MinecraftReflection.setMinecraftSession(minecraft, joiner.createSessionObject());
         connection = NetworkManager.createNetworkManagerAndConnect(InetAddress.getByName("203.0.113.1"), 25565, false);
         connection.sendPacket(new C00Handshake(47, "203.0.113.1", 25565, EnumConnectionState.LOGIN));
         long deadline = System.currentTimeMillis() + 5000L;
         while (!seen.isDone() && System.currentTimeMillis() < deadline) {
            connection.processReceivedPackets();
            Thread.sleep(20L);
         }
         String result = seen.get(1, TimeUnit.SECONDS);
         if (!result.equals("203.0.113.1:25565 packet 0")) {
            throw new IllegalStateException("Proxied connection carried " + result);
         }
         LOGGER.info("Proxy routing verified: {}", result);
      } catch (Exception failure) {
         throw new IllegalStateException("Proxy routing failed", failure);
      } finally {
         if (connection != null) {
            connection.closeChannel(new ChatComponentText("Smoke test finished"));
         }
         MinecraftReflection.setMinecraftSession(minecraft, previous);
         this.plain.deleteAccount(joiner);
         storage.setNetworkProfile(this.alpha, alphaNetwork);
      }
   }

   /** Clicks the blurred value last drawn for {@code value}, as a player would to reveal it. */
   private static void clickSecret(GuiScreen screen, String value) {
      try {
         Class<?> secrets = Class.forName("dev.pugrilla.altmanager.gui.SecretText");
         Field boxesField = secrets.getDeclaredField("BOXES");
         boxesField.setAccessible(true);
         for (Object box : new ArrayList<>((List<?>)boxesField.get(null))) {
            Field valueField = box.getClass().getDeclaredField("value");
            valueField.setAccessible(true);
            if (!value.equals(valueField.get(box))) {
               continue;
            }
            float[] edges = new float[4];
            String[] names = {"left", "top", "right", "bottom"};
            for (int i = 0; i < 4; i++) {
               Field edge = box.getClass().getDeclaredField(names[i]);
               edge.setAccessible(true);
               edges[i] = edge.getFloat(box);
            }
            Method click = GuiScreen.class.getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
            click.setAccessible(true);
            click.invoke(screen, (int)((edges[0] + edges[2]) / 2), (int)((edges[1] + edges[3]) / 2), 0);
            LOGGER.info("Clicked the hidden {}", value);
            return;
         }
      } catch (ReflectiveOperationException failure) {
         throw new IllegalStateException(failure);
      }
      throw new IllegalStateException("No hidden value " + value + " was drawn");
   }

   private static void key(GuiScreen screen, int keyCode) {
      try {
         Method method = GuiScreen.class.getDeclaredMethod("keyTyped", char.class, int.class);
         method.setAccessible(true);
         method.invoke(screen, '\0', keyCode);
      } catch (ReflectiveOperationException failure) {
         throw new IllegalStateException(failure);
      }
   }
}
