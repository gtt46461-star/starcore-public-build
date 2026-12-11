import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import jdk.internal.org.objectweb.asm.*;

public class ClassDetails {
    public static void main(String[] args) throws Exception {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(args[1])));
             Stream<Path> paths = Files.walk(Path.of(args[0]))) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".class")).sorted().toList()) {
                ClassReader reader = new ClassReader(Files.readAllBytes(file));
                String owner = reader.getClassName();
                out.printf("H\t%s\t%s\t%s\t%d%n", owner, reader.getSuperName(), String.join(",", reader.getInterfaces()), reader.getAccess());
                reader.accept(new ClassVisitor(Opcodes.ASM8) {
                    public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exceptions) {
                        return new MethodVisitor(Opcodes.ASM8) {
                            int line = -1, first = Integer.MAX_VALUE, last = -1;
                            public void visitLineNumber(int number, Label label) {
                                line = number; first = Math.min(first, number); last = Math.max(last, number);
                            }
                            public void visitFieldInsn(int op, String target, String field, String type) {
                                out.printf("F\t%s\t%s%s\t%d\t%s\t%s\t%s\t%d%n", owner, name, desc, line, target, field, type, op);
                            }
                            public void visitEnd() {
                                out.printf("L\t%s\t%s%s\t%d\t%d%n", owner, name, desc, last < 0 ? -1 : first, last);
                            }
                        };
                    }
                }, ClassReader.SKIP_FRAMES);
            }
        }
    }
}
