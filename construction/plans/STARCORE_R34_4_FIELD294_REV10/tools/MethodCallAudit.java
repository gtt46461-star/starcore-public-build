import java.io.*;
import java.nio.file.*;
import java.util.stream.*;
import jdk.internal.org.objectweb.asm.*;

/** Emit class/source mappings, definitions and explicit method-call instructions in sorted class order. */
public class MethodCallAudit {
    public static void main(String[] args) throws Exception {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(args[1])));
             Stream<Path> paths = Files.walk(Path.of(args[0]))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".class")).sorted().toList()) {
                ClassReader reader = new ClassReader(Files.readAllBytes(path));
                String owner = reader.getClassName();
                reader.accept(new ClassVisitor(Opcodes.ASM8) {
                    public void visitSource(String source, String debug) {
                        out.println("S\t" + owner + "\t" + source);
                    }
                    public MethodVisitor visitMethod(int flags, String name, String desc, String signature, String[] exceptions) {
                        out.println("M\t" + owner + "\t" + name + desc + "\t" + flags);
                        return new MethodVisitor(Opcodes.ASM8) {
                            int line = -1;
                            public void visitLineNumber(int n, Label label) { line = n; }
                            void record(String target, String member, String descriptor, String kind) {
                                out.println("C\t" + owner + "\t" + name + desc + "\t" + line + "\t" + target + "\t" + member + descriptor + "\t" + kind);
                            }
                            public void visitMethodInsn(int opcode, String type, String member, String descriptor, boolean itf) {
                                record(type, member, descriptor, Integer.toString(opcode));
                            }
                            public void visitInvokeDynamicInsn(String member, String descriptor, Handle bootstrap, Object... arguments) {
                                for (Object arg : arguments) {
                                    if (arg instanceof Handle h && h.getTag() >= Opcodes.H_INVOKEVIRTUAL) {
                                        record(h.getOwner(), h.getName(), h.getDesc(), "HANDLE");
                                    }
                                }
                            }
                        };
                    }
                }, ClassReader.SKIP_FRAMES);
            }
        }
    }
}
