package dev.pugrilla.altmanager.skin;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.minecraft.MinecraftProfileTexture.Type;
import dev.pugrilla.altmanager.AltManager;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/** Shared, UUID-keyed skin and cape textures for every account row, head button and preview. */
public final class PlayerHeadCache {
   private final AltManager manager;
   private final SkinProfileCache disk;
   private final Map<UUID, Entry> entries = new ConcurrentHashMap<>();

   /** Immutable snapshot of what is currently known about a profile's textures. */
   public static final class Textures {
      public static final Textures EMPTY = new Textures(null, null, false, false);
      private final ResourceLocation skin;
      private final ResourceLocation cape;
      private final boolean slim;
      private final boolean resolved;

      private Textures(ResourceLocation skin, ResourceLocation cape, boolean slim, boolean resolved) {
         this.skin = skin;
         this.cape = cape;
         this.slim = slim;
         this.resolved = resolved;
      }

      public ResourceLocation getSkin() { return this.skin; }
      public ResourceLocation getCape() { return this.cape; }
      public boolean isSlim() { return this.slim; }
      /** True once a profile lookup finished, so "no cape" can be told apart from "still loading". */
      public boolean isResolved() { return this.resolved; }
   }

   private static final class Entry {
      private volatile ResourceLocation resource;
      private volatile ResourceLocation cape;
      private volatile boolean slim;
      private volatile boolean resolved;
      private final AtomicBoolean loading = new AtomicBoolean();
      private volatile long nextCheck;
      private volatile int generation;
      private boolean invalidated;
   }

   public PlayerHeadCache(AltManager manager) {
      this.manager = manager;
      this.disk = new SkinProfileCache(manager.getStorageManager().getDirectory().toPath().resolve("heads"));
   }

   public ResourceLocation get(UUID uuid, String username) {
      return this.entry(uuid, username).resource;
   }

   public Textures getTextures(UUID uuid, String username) {
      Entry entry = this.entry(uuid, username);
      return new Textures(entry.resource, entry.cape, entry.slim, entry.resolved);
   }

   private Entry entry(UUID uuid, String username) {
      Entry entry = this.entries.computeIfAbsent(uuid, key -> new Entry());
      if (System.currentTimeMillis() >= entry.nextCheck && entry.loading.compareAndSet(false, true)) {
         int generation = entry.generation;
         try {
            this.manager.getSkinThreadPool().execute(() -> this.load(uuid, username, entry, generation));
         } catch (RuntimeException failure) {
            entry.nextCheck = System.currentTimeMillis() + 300000L;
            entry.loading.set(false);
         }
      }
      return entry;
   }

   private void load(UUID uuid, String username, Entry entry, int generation) {
      long retry = 300000L;
      try {
         MinecraftProfileTexture cachedSkin;
         MinecraftProfileTexture cachedCape;
         synchronized (entry) {
            if (generation != entry.generation) {
               return;
            }
            cachedSkin = entry.invalidated ? null : this.disk.read(uuid);
            cachedCape = entry.invalidated ? null : this.disk.readCape(uuid);
         }
         if (cachedSkin != null) {
            this.loadTexture(cachedSkin, cachedCape, entry, generation);
            if (this.disk.isFresh(uuid, System.currentTimeMillis())) {
               retry = 86400000L;
               return;
            }
         }
         Minecraft minecraft = Minecraft.getMinecraft();
         GameProfile profile = minecraft.getSessionService().fillProfileProperties(new GameProfile(uuid, username), true);
         Map<Type, MinecraftProfileTexture> textures = minecraft.getSessionService().getTextures(profile, false);
         MinecraftProfileTexture skin = textures.get(Type.SKIN);
         MinecraftProfileTexture cape = textures.get(Type.CAPE);
         if (skin != null) {
            synchronized (entry) {
               if (generation != entry.generation) {
                  return;
               }
               try {
                  this.disk.write(uuid, skin, cape);
               } catch (IOException failure) {
                  this.manager.getLogger().debug("Could not cache player skin metadata");
               }
               entry.invalidated = false;
            }
            this.loadTexture(skin, cape, entry, generation);
            retry = 86400000L;
         }
      } catch (Exception failure) {
         this.manager.getLogger().debug("Player skin unavailable; keeping cached/default head");
      } finally {
         synchronized (entry) {
            if (generation == entry.generation) {
               entry.loading.set(false);
               entry.nextCheck = System.currentTimeMillis() + retry;
            }
         }
      }
   }

   private void loadTexture(MinecraftProfileTexture skin, MinecraftProfileTexture cape, Entry entry, int generation) {
      Minecraft minecraft = Minecraft.getMinecraft();
      minecraft.addScheduledTask(() -> {
         synchronized (entry) {
            if (generation != entry.generation) {
               return;
            }
            entry.slim = "slim".equals(skin.getMetadata("model"));
            entry.resolved = true;
            minecraft.getSkinManager().loadSkin(skin, Type.SKIN, (type, resource, loaded) -> {
               synchronized (entry) {
                  if (generation == entry.generation) {
                     entry.resource = resource;
                  }
               }
            });
            if (cape != null) {
               minecraft.getSkinManager().loadSkin(cape, Type.CAPE, (type, resource, loaded) -> {
                  synchronized (entry) {
                     if (generation == entry.generation) {
                        entry.cape = resource;
                     }
                  }
               });
            } else {
               entry.cape = null;
            }
         }
      });
   }

   public void invalidate(UUID uuid) {
      Entry entry = this.entries.computeIfAbsent(uuid, key -> new Entry());
      synchronized (entry) {
         ++entry.generation;
         entry.invalidated = true;
         entry.resolved = false;
         entry.loading.set(false);
         entry.nextCheck = 0L;
      }
      this.manager.getSkinThreadPool().execute(() -> {
         synchronized (entry) {
            if (!entry.invalidated) {
               return;
            }
            try {
               this.disk.invalidate(uuid);
            } catch (IOException failure) {
               this.manager.getLogger().debug("Could not invalidate player head cache");
            }
         }
      });
   }
}
