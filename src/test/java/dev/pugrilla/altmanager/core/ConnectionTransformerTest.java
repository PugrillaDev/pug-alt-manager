package dev.pugrilla.altmanager.core;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import static org.junit.Assert.*;

/** Applies the transformer to the real NetworkManager on the test classpath. */
public class ConnectionTransformerTest {
   private static byte[] networkManager() throws Exception {
      try (InputStream in = ConnectionTransformerTest.class.getClassLoader().getResourceAsStream("net/minecraft/network/NetworkManager.class")) {
         assertNotNull("NetworkManager is not on the test classpath", in);
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();
         byte[] buffer = new byte[8192];
         int read;
         while ((read = in.read(buffer)) >= 0) {
            bytes.write(buffer, 0, read);
         }
         return bytes.toByteArray();
      }
   }

   private static List<String> calls(byte[] bytes) {
      List<String> calls = new ArrayList<>();
      new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM5) {
         @Override
         public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM5) {
               @Override
               public void visitMethodInsn(int opcode, String owner, String methodName, String methodDesc, boolean itf) {
                  if (methodName.equals("connect")) {
                     calls.add(owner + "." + methodName + methodDesc);
                  }
               }
            };
         }
      }, 0);
      return calls;
   }

   @Test public void routesTheRemoteConnectAndLeavesLocalOnes() throws Exception {
      byte[] original = networkManager();
      byte[] rewritten = new ConnectionTransformer().transform("ek", ConnectionTransformer.TARGET, original);
      assertEquals(1, ConnectionTransformer.getRewrittenCalls());
      List<String> calls = calls(rewritten);
      assertTrue(calls.toString(), calls.contains("dev/pugrilla/altmanager/network/ConnectionRouter.connect(Lio/netty/bootstrap/Bootstrap;Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;"));
      assertFalse(calls.toString(), calls.contains("io/netty/bootstrap/Bootstrap.connect(Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;"));
      assertTrue("the integrated server's local connect must stay vanilla",
         calls.contains("io/netty/bootstrap/Bootstrap.connect(Ljava/net/SocketAddress;)Lio/netty/channel/ChannelFuture;"));
   }

   @Test public void leavesOtherClassesAlone() throws Exception {
      byte[] original = networkManager();
      assertSame(original, new ConnectionTransformer().transform("ek", "net.minecraft.network.NetworkSystem", original));
   }
}
