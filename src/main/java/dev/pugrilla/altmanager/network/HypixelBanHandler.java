package dev.pugrilla.altmanager.network;

import dev.pugrilla.altmanager.AltManager;

import java.util.List;
import java.util.UUID;
import net.minecraft.util.IChatComponent;

/** Records Hypixel ban state from login disconnect messages. */
public final class HypixelBanHandler {
   public static final long PERMANENT_BAN = -2L;
   public static final long NOT_BANNED = -1L;
   public static final long UNKNOWN = 0L;
   private final AltManager altManager;

   public HypixelBanHandler(AltManager altmanager) {
      this.altManager = altmanager;
   }

   public void handleDisconnectMessage(UUID uuid, IChatComponent message) {
      if (message == null) {
         return;
      }
      List<IChatComponent> siblings = message.getSiblings();
      if (siblings.isEmpty()) {
         return;
      }
      String text = siblings.get(0).getUnformattedText();
      if (!text.contains("blocked") && !text.contains("banned")) {
         return;
      }
      long expiry;
      if (text.startsWith("You are permanently banned from this server!")) {
         expiry = PERMANENT_BAN;
      } else if (text.equals("You are temporarily banned for ") && siblings.size() > 1) {
         try {
            expiry = System.currentTimeMillis() + parseBanDuration(siblings.get(1).getUnformattedText());
         } catch (RuntimeException failure) {
            this.altManager.getLogger().warn("Unable to parse ban expiry length", failure);
            return;
         }
      } else {
         return;
      }
      this.altManager.getStorageManager().setBanExpiry(uuid, expiry);
   }

   static long parseBanDuration(String text) {
      long duration = 0L;
      for (String part : text.trim().split(" ")) {
         if (part.length() < 2) {
            throw new IllegalArgumentException("Invalid ban duration: " + text);
         }
         char unit = part.charAt(part.length() - 1);
         int amount = Integer.parseInt(part.substring(0, part.length() - 1));
         if (amount < 0) {
            throw new IllegalArgumentException("Negative ban duration: " + text);
         }
         switch (unit) {
            case 's':
               duration += amount * 1000L;
               break;
            case 'm':
               duration += amount * 60000L;
               break;
            case 'h':
               duration += amount * 3600000L;
               break;
            case 'd':
               duration += amount * 86400000L;
               break;
            default:
               throw new IllegalArgumentException("Unknown ban duration unit: " + text);
         }
      }
      if (duration <= 0L) {
         throw new IllegalArgumentException("Empty ban duration: " + text);
      }
      return duration;
   }
}
