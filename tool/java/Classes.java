import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/** Which classes there are, what they are made from and what is in them. */
final class Classes {
    /** One class: what it extends and implements, and its members as "name descriptor". */
    record Info(String above, String[] beside, Set<String> members, boolean open) {}

    final Map<String, Info> all = new HashMap<>();

    /** The class that really has a member, looked for upwards from the one it was called on. Null when there is none. */
    String home(String owner, String member) {
        Deque<String> look = new ArrayDeque<>();
        look.add(owner);
        while (!look.isEmpty()) {
            String at = look.poll();
            Info i = all.get(at);
            if (i == null) continue;
            if (i.members.contains(member)) return at;
            if (i.above != null) look.add(i.above);
            for (String b : i.beside) look.add(b);
        }
        return null;
    }

    /** Every class above this one in which there is a name for the member. */
    String named(String owner, String name, String descriptor, Names names) {
        Deque<String> look = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        look.add(owner);
        while (!look.isEmpty()) {
            String at = look.poll();
            if (at == null || !seen.add(at)) continue;
            String found = names.members.get(at + " " + name + " " + descriptor);
            if (found != null) return found;
            Info i = all.get(at);
            if (i == null) continue;
            look.add(i.above);
            for (String b : i.beside) look.add(b);
        }
        return null;
    }

    void add(byte[] classFile) {
        ClassReader r = new ClassReader(classFile);
        Set<String> members = new HashSet<>();
        r.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public FieldVisitor visitField(int access, String name, String d, String signature, Object value) {
                members.add(name + " " + d);
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String d, String signature, String[] thrown) {
                members.add(name + " " + d);
                return null;
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        all.put(r.getClassName(), new Info(r.getSuperName(), r.getInterfaces(), members, (r.getAccess() & Opcodes.ACC_PUBLIC) != 0));
    }

    void addJar(Path jar) throws IOException {
        try (ZipFile z = new ZipFile(jar.toFile())) {
            for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) {
                if (!e.getName().endsWith(".class") || e.getName().startsWith("META-INF/")) continue;
                try (InputStream in = z.getInputStream(e)) {
                    add(in.readAllBytes());
                }
            }
        }
    }

    /**
     * The game to compile against: Mojang's names, nothing in the methods, and readable for a compiler older than the game. Small, and good for nothing else.
     *
     * @param sold the classes as they are in the jar, for who extends whom
     */
    static void headers(Path from, Path to, Names back, Classes sold) throws IOException {
        Remapper names = remapper(back, sold);
        Path part = to.resolveSibling(to.getFileName() + ".part");
        try (ZipFile z = new ZipFile(from.toFile()); OutputStream out = Files.newOutputStream(part); ZipOutputStream o = new ZipOutputStream(out)) {
            for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) {
                if (!e.getName().endsWith(".class") || e.getName().startsWith("META-INF/")) continue;
                ClassReader r;
                try (InputStream in = z.getInputStream(e)) {
                    r = new ClassReader(in.readAllBytes());
                }
                ClassWriter w = new ClassWriter(0);
                r.accept(new ClassRemapper(new ClassVisitor(Opcodes.ASM9, w) {
                    @Override
                    public void visit(int version, int access, String name, String signature, String above, String[] beside) {
                        super.visit(Math.min(version, Opcodes.V17), access, name, signature, above, beside);
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String name, String d, String signature, String[] thrown) {
                        return (access & Opcodes.ACC_SYNTHETIC) != 0 && name.startsWith("lambda$") ? null : super.visitMethod(access, name, d, signature, thrown);
                    }
                }, names), ClassReader.SKIP_CODE);
                o.putNextEntry(new ZipEntry(names.map(r.getClassName()) + ".class"));
                o.write(w.toByteArray());
                o.closeEntry();
            }
        }
        Files.move(part, to);
    }

    /** Other names for everything, also for what overrides something of the game and for lambdas that stand for something of the game. */
    static Remapper remapper(Names names, Classes known) {
        return new Remapper(Opcodes.ASM9) {
            @Override
            public String map(String type) {
                return names.type(type);
            }

            @Override
            public String mapMethodName(String owner, String name, String d) {
                if (name.startsWith("<") || owner.startsWith("[")) return name;
                String other = known.named(owner, name, d, names);
                return other == null ? name : other;
            }

            @Override
            public String mapFieldName(String owner, String name, String d) {
                String other = known.named(owner, name, d, names);
                return other == null ? name : other;
            }

            @Override
            public String mapRecordComponentName(String owner, String name, String d) {
                return mapFieldName(owner, name, d);
            }

            @Override
            public String mapInvokeDynamicMethodName(String name, String d) { // the type it gives back is the interface it stands for
                int at = d.indexOf(")L");
                Info i = at < 0 ? null : known.all.get(d.substring(at + 2, d.length() - 1));
                if (i == null) return name;
                String owner = d.substring(at + 2, d.length() - 1);
                for (String m : i.members) {
                    if (!m.startsWith(name + " (")) continue;
                    String other = known.named(owner, name, m.substring(name.length() + 1), names);
                    if (other != null) return other;
                }
                return name;
            }
        };
    }
}
