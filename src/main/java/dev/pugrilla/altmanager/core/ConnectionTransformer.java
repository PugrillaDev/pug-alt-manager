package dev.pugrilla.altmanager.core;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Rewrites the one {@code Bootstrap.connect(InetAddress, int)} call in {@code NetworkManager.func_181124_a}, which
 * every server join and server list ping goes through, into a call to the connection router. The router takes the
 * same arguments and returns the same future, so the stack and the rest of the method are untouched.
 */
public final class ConnectionTransformer implements IClassTransformer {
   static final String TARGET = "net.minecraft.network.NetworkManager";
   private static final String BOOTSTRAP = "io/netty/bootstrap/Bootstrap";
   private static final String CONNECT_DESC = "(Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;";
   private static final String ROUTER = "dev/pugrilla/altmanager/network/ConnectionRouter";
   private static final String ROUTER_DESC = "(Lio/netty/bootstrap/Bootstrap;Ljava/net/InetAddress;I)Lio/netty/channel/ChannelFuture;";
   private static volatile int rewrittenCalls;

   /** How many connect calls were routed; 1 once NetworkManager has loaded with the coremod active. */
   public static int getRewrittenCalls() {
      return rewrittenCalls;
   }

   @Override
   public byte[] transform(String name, String transformedName, byte[] basicClass) {
      if (basicClass == null || !TARGET.equals(transformedName)) {
         return basicClass;
      }
      byte[] rewritten = rewrite(basicClass);
      if (rewrittenCalls == 1) {
         LogManager.getLogger("Pug Alt Manager").info("Routing server connections for proxies and IP locks");
      } else {
         LogManager.getLogger("Pug Alt Manager").warn("Expected one connect call in NetworkManager, rewrote {}; proxies and IP locks may not apply", rewrittenCalls);
      }
      return rewritten;
   }

   static byte[] rewrite(byte[] basicClass) {
      ClassReader reader = new ClassReader(basicClass);
      ClassWriter writer = new ClassWriter(reader, 0);
      int[] count = {0};
      reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
         @Override
         public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, name, desc, signature, exceptions)) {
               @Override
               public void visitMethodInsn(int opcode, String owner, String methodName, String methodDesc, boolean itf) {
                  if (opcode == Opcodes.INVOKEVIRTUAL && BOOTSTRAP.equals(owner) && "connect".equals(methodName) && CONNECT_DESC.equals(methodDesc)) {
                     super.visitMethodInsn(Opcodes.INVOKESTATIC, ROUTER, "connect", ROUTER_DESC, false);
                     count[0]++;
                     return;
                  }
                  super.visitMethodInsn(opcode, owner, methodName, methodDesc, itf);
               }
            };
         }
      }, 0);
      rewrittenCalls = count[0];
      return count[0] == 0 ? basicClass : writer.toByteArray();
   }
}
