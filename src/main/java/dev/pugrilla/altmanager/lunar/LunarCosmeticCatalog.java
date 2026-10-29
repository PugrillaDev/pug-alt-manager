package dev.pugrilla.altmanager.lunar;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Names and categories for Lunar Client cosmetic ids, from a snapshot of the Lunar locker catalog bundled as a
 * tab-separated resource. Lunar only sends ids over the wire, so this is what turns 9553 into a readable name.
 */
public final class LunarCosmeticCatalog {
   private static final String RESOURCE = "/assets/pugaltmanager/lunar-cosmetics.tsv";
   private static volatile Map<Integer, Entry> entries;

   public static final class Entry {
      private final int id;
      private final String name;
      private final String category;

      Entry(int id, String name, String category) {
         this.id = id;
         this.name = name;
         this.category = category;
      }

      public int getId() { return this.id; }
      public String getName() { return this.name; }
      /** Lunar's internal category key, such as {@code cloak} or {@code dragon_wings}. */
      public String getCategory() { return this.category; }

      /** The category as a label: {@code dragon_wings} becomes "Dragon wings". */
      public String getCategoryLabel() {
         return categoryLabel(this.category);
      }
   }

   private LunarCosmeticCatalog() {
   }

   public static Entry get(int id) {
      return entries().get(id);
   }

   public static int size() {
      return entries().size();
   }

   /** "Name (Category)" when the id is known, otherwise "Cosmetic #id". */
   public static String describe(int id) {
      Entry entry = get(id);
      return entry == null ? "Cosmetic #" + id : entry.getName() + " (" + entry.getCategoryLabel() + ")";
   }

   public static String categoryLabel(String category) {
      if (category == null || category.isEmpty()) {
         return "Other";
      }
      String spaced = category.replace('_', ' ').toLowerCase(Locale.ROOT);
      return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
   }

   private static Map<Integer, Entry> entries() {
      Map<Integer, Entry> loaded = entries;
      if (loaded == null) {
         synchronized (LunarCosmeticCatalog.class) {
            loaded = entries;
            if (loaded == null) {
               entries = loaded = load();
            }
         }
      }
      return loaded;
   }

   private static Map<Integer, Entry> load() {
      Map<Integer, Entry> map = new HashMap<>();
      try (InputStream stream = LunarCosmeticCatalog.class.getResourceAsStream(RESOURCE)) {
         if (stream == null) {
            return Collections.emptyMap();
         }
         BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
         String line;
         while ((line = reader.readLine()) != null) {
            String[] parts = line.split("\t", -1);
            if (parts.length < 3 || parts[0].isEmpty()) {
               continue;
            }
            try {
               int id = Integer.parseInt(parts[0]);
               map.put(id, new Entry(id, parts[1], parts[2]));
            } catch (NumberFormatException ignored) {
            }
         }
      } catch (IOException | RuntimeException failure) {
         return Collections.unmodifiableMap(map);
      }
      return Collections.unmodifiableMap(map);
   }
}
