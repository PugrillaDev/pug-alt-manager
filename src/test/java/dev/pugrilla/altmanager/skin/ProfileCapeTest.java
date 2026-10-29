package dev.pugrilla.altmanager.skin;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileCapeTest {
   private static final String PROFILE = "{\"id\":\"069a79f444e94726a5befca90e38aaf5\",\"name\":\"Notch\","
      + "\"skins\":[{\"id\":\"s1\",\"state\":\"ACTIVE\",\"url\":\"http://textures.minecraft.net/texture/aa\",\"variant\":\"CLASSIC\"}],"
      + "\"capes\":[{\"id\":\"c1\",\"state\":\"INACTIVE\",\"url\":\"http://textures.minecraft.net/texture/bb\",\"alias\":\"Migrator\"},"
      + "{\"id\":\"c2\",\"state\":\"ACTIVE\",\"url\":\"http://textures.minecraft.net/texture/cc\",\"alias\":\"15th Anniversary\"},"
      + "{\"id\":\"c3\",\"state\":\"INACTIVE\",\"url\":\"https://evil.example/texture/dd\",\"alias\":\"Fake\"},"
      + "{\"id\":\"c4\",\"state\":\"INACTIVE\",\"url\":\"http://textures.minecraft.net/texture/ee\"}]}";

   @Test public void parsesOwnedCapesAndSkipsUntrustedHosts() {
      List<ProfileCape> capes = ProfileCape.parse(PROFILE);
      assertEquals(3, capes.size());
      assertEquals("Migrator", capes.get(0).getAlias());
      assertFalse(capes.get(0).isActive());
      assertTrue(capes.get(1).isActive());
      assertEquals("15th Anniversary", capes.get(1).getAlias());
      assertEquals("Cape", capes.get(2).getAlias());
      assertTrue(capes.get(0).withActive(true).isActive());
      assertEquals("c1", capes.get(0).withActive(true).getId());
   }

   @Test public void profilesWithoutCapesOrBrokenJsonGiveEmptyLists() {
      assertTrue(ProfileCape.parse("{\"id\":\"x\",\"name\":\"y\"}").isEmpty());
      assertTrue(ProfileCape.parse("{\"capes\":\"nope\"}").isEmpty());
      assertTrue(ProfileCape.parse("not json").isEmpty());
   }
}
