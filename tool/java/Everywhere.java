import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/**
 * Makes the one jar for every version and every loader.
 *
 * <p>The sources are compiled once for every line of families.txt, against the game with Mojang's names. Every method, field and class of the game that is used is then
 * looked for in all versions the build is meant for; then the build is written once for each set of names, each in a package of its own.
 */
public final class Everywhere {
    private static final String HOME = "io/github/benbiradam/forkioama/";
    /** This build keeps its package, so that a mod that comes with the jar for Forge 1.20.1 and one that uses it find the same screen to build on. */
    private static final String PLAIN = "1.20.1 srg";

    record Family(String against, List<String> versions, List<String> names) {}

    private final Path project;
    private final Path games;
    private final Path work;
    private final Map<String, Classes> read = new HashMap<>();
    private final Map<String, byte[]> jar = new TreeMap<>();
    private int wrong;

    private Everywhere(Path project, Path games) {
        this.project = project;
        this.games = games;
        work = project.resolve("build/everywhere");
    }

    /** project, folder for the games, version of the mod, jar to write, and versions of the game when it shall not be all of them */
    public static void main(String[] a) throws Exception {
        Everywhere e = new Everywhere(Path.of(a[0]), Path.of(a[1]));
        e.make(a[2], Path.of(a[3]), Arrays.asList(a).subList(4, a.length));
        if (e.wrong > 0) {
            System.err.println(e.wrong + " things are not there in every version");
            System.exit(1);
        }
    }

    /** So that 1.9 comes before 1.10. */
    static String order(String version) {
        return Arrays.stream(version.split("\\.")).map(n -> String.format("%04d", Integer.parseInt(n))).collect(Collectors.joining("."));
    }

    private void make(String version, Path to, List<String> only) throws Exception {
        List<Family> families = new ArrayList<>();
        for (String line : Files.readAllLines(project.resolve("tool/families.txt"))) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] p = line.trim().split("\\s{2,}");
            if (only.isEmpty() || only.contains(p[0])) families.add(new Family(p[0], List.of(p[1].split(" ")), List.of(p[2].split(" "))));
        }
        List<String> all = families.stream().flatMap(f -> f.versions.stream()).toList();
        all.parallelStream().forEach(v -> {
            try {
                Fetch.game(v, games.resolve(v), games.resolve("libraries"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });

        Map<String, byte[]> common = compile("common", logger(), files(project.resolve("loader")).stream().filter(p -> p.toString().endsWith(".java")).toList(), files(source("core")), files(source("api")), List.of(source("Forkioama.java")));
        common.keySet().removeIf(n -> n.startsWith("net/"));
        common.forEach((n, b) -> jar.put(n + ".class", b));

        StringBuilder builds = new StringBuilder();
        for (Family f : families) {
            long from = System.nanoTime();
            Map<String, byte[]> made = compile(f);
            if (made == null) continue;
            check(f, made);
            for (String names : f.names) {
                boolean plain = (f.against + " " + names).equals(PLAIN);
                String at = plain ? HOME : HOME + "on/" + names + "_" + f.against.replace('.', '_') + "/";
                write(f, made, names, at);
                for (String v : f.versions) builds.append(v).append(' ').append(names).append(' ').append(at.replace('/', '.')).append("client.ClientSetup\n");
            }
            System.out.printf("%-8s %d classes for %s, %d ms%n", f.against, made.size(), String.join(", ", f.versions), (System.nanoTime() - from) / 1_000_000);
        }
        jar.put(HOME + "builds.txt", builds.toString().getBytes(StandardCharsets.UTF_8));

        Map<String, String> words = Map.of("version", version, "oldest", all.get(0), "newest", all.get(all.size() - 1));
        for (Path root : List.of(project.resolve("src/main/resources"), project.resolve("loader/resources"))) {
            for (Path p : files(root)) {
                byte[] b = Files.readAllBytes(p);
                if (root.getParent().endsWith("loader")) {
                    String text = new String(b, StandardCharsets.UTF_8);
                    for (Map.Entry<String, String> w : words.entrySet()) text = text.replace("${" + w.getKey() + "}", w.getValue());
                    b = text.getBytes(StandardCharsets.UTF_8);
                }
                jar.put(root.relativize(p).toString().replace(File.separatorChar, '/'), b);
            }
        }
        jar.put("LICENSE", Files.readAllBytes(project.resolve("LICENSE")));
        String manifest = "Manifest-Version: 1.0\r\nSpecification-Title: forkioama\r\nSpecification-Vendor: Ezw1n\r\nSpecification-Version: 1\r\nImplementation-Title: forkioama\r\nImplementation-Version: "
                + version + "\r\nImplementation-Vendor: Ezw1n\r\n\r\n";
        Files.createDirectories(to.toAbsolutePath().getParent());
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(to))) {
            put(z, "META-INF/MANIFEST.MF", manifest.getBytes(StandardCharsets.UTF_8));
            for (Map.Entry<String, byte[]> e : jar.entrySet()) put(z, e.getKey(), e.getValue());
        }
        System.out.println(to + ", " + Files.size(to) / 1024 + " KB, " + all.size() + " versions of the game");
    }

    private static void put(ZipOutputStream z, String name, byte[] what) throws IOException {
        ZipEntry e = new ZipEntry(name);
        e.setTime(1767225600000L); // the same sources make the same jar
        z.putNextEntry(e);
        z.write(what);
        z.closeEntry();
    }

    private Path source(String in) {
        return project.resolve("src/main/java").resolve(HOME + in);
    }

    private static List<Path> files(Path root) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(Files::isRegularFile).sorted().toList();
        }
    }

    // ---- the game ------------------------------------------------------------------------------------------------------------------------

    private Path headers(String version) throws IOException {
        Path at = games.resolve(version);
        Path headers = at.resolve("headers.jar");
        if (!Files.exists(headers)) {
            Classes sold = new Classes();
            sold.addJar(at.resolve("client.jar"));
            Classes.headers(at.resolve("client.jar"), headers, plain(version) ? new Names() : Names.mojang(at.resolve("mappings.txt")).back(), sold);
        }
        return headers;
    }

    /** Some libraries of the newest versions are made for a newer Java than the compiler here knows: then only what is in them, without how it works. */
    private static Path readable(Path library) throws IOException {
        try (ZipFile z = new ZipFile(library.toFile())) {
            ZipEntry some = z.stream().map(e -> (ZipEntry) e).filter(e -> e.getName().endsWith(".class") && !e.getName().startsWith("META-INF/") && !e.getName().equals("module-info.class")).findFirst().orElse(null);
            if (some == null) return library;
            byte[] head = z.getInputStream(some).readNBytes(8);
            if ((head[7] & 255) <= Runtime.version().feature() + 44) return library;
        }
        Path to = library.resolveSibling(library.getFileName().toString().replace(".jar", ".headers"));
        if (!Files.exists(to)) Classes.headers(library, to, new Names(), new Classes());
        return to;
    }

    private boolean plain(String version) {
        return !Files.exists(games.resolve(version).resolve("mappings.txt"));
    }

    private Classes game(String version) throws IOException {
        Classes c = read.get(version);
        if (c == null) {
            c = new Classes();
            c.addJar(headers(version));
            read.put(version, c);
        }
        return c;
    }

    /** From Mojang's names to those the game has while it runs. */
    private Names names(String version, String kind) throws IOException {
        Path at = games.resolve(version);
        if (kind.equals("mojang")) return new Names();
        Names sold = Names.mojang(at.resolve("mappings.txt"));
        if (kind.equals("fabric")) return sold.then(Names.fabric(at.resolve("intermediary.jar")));
        Map<String, String> fields = new HashMap<>();
        sold.members.forEach((k, name) -> {
            String[] p = k.split(" ");
            if (!p[2].startsWith("(")) fields.put(sold.type(p[0]) + " " + name, sold.descriptor(p[2]));
        });
        Names forge = Names.forge(at.resolve("mcp.zip"), fields);
        Names n = sold.then(forge);
        n.classes.clear(); // only the members have other names there
        return n;
    }

    // ---- the mod -------------------------------------------------------------------------------------------------------------------------

    /** The shared sources, and of every file in game/ the newest that is not newer than this version. */
    private Map<String, byte[]> compile(Family f) throws IOException {
        Map<String, Path> parts = new TreeMap<>();
        try (Stream<Path> s = Files.list(project.resolve("game"))) {
            for (Path d : s.sorted(Comparator.comparing(p -> order(p.getFileName().toString()))).toList()) {
                if (order(d.getFileName().toString()).compareTo(order(f.against)) > 0) break;
                for (Path p : files(d)) parts.put(p.getFileName().toString(), p);
            }
        }
        List<Path> path = new ArrayList<>();
        path.add(headers(f.against));
        for (String l : Files.readAllLines(games.resolve(f.against).resolve("libraries.txt"))) path.add(readable(games.resolve("libraries").resolve(l)));
        path.add(work.resolve("common"));
        return compile(f.against, path, files(source("client")), List.copyOf(parts.values()));
    }

    /** The game's logger, all that the parts without the game need. */
    private List<Path> logger() throws IOException {
        try (Stream<Path> s = Files.walk(games.resolve("libraries"))) {
            return s.filter(p -> p.getFileName().toString().matches("slf4j-api-.*\\.jar")).limit(1).toList();
        }
    }

    @SafeVarargs
    private Map<String, byte[]> compile(String name, List<Path> path, List<Path>... sources) throws IOException {
        Path to = work.resolve(name);
        if (Files.exists(to)) for (Path p : files(to)) Files.delete(p);
        Files.createDirectories(to);
        JavaCompiler c = ToolProvider.getSystemJavaCompiler();
        StringWriter said = new StringWriter();
        try (StandardJavaFileManager m = c.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            List<String> how = List.of("--release", "17", "-proc:none", "-nowarn", "-XDignore.symbol.file", "-Xlint:-options", "-parameters", "-d", to.toString(), "-cp",
                    path.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator)));
            List<Path> all = Arrays.stream(sources).flatMap(List::stream).toList();
            if (!c.getTask(said, m, null, how, null, m.getJavaFileObjectsFromPaths(all)).call()) {
                System.err.println("---- " + name + "\n" + said);
                wrong++;
                return null;
            }
        }
        Map<String, byte[]> out = new LinkedHashMap<>();
        for (Path p : files(to)) out.put(to.relativize(p).toString().replace(File.separatorChar, '/').replace(".class", ""), Files.readAllBytes(p));
        return out;
    }

    /** Is everything that is used there in every version, and has it the same name while the game runs? And does what is overridden still exist? */
    private void check(Family f, Map<String, byte[]> made) throws IOException {
        TreeSet<String> uses = new TreeSet<>(); // "class name descriptor", or only "class"
        TreeSet<String> overrides = new TreeSet<>();
        for (byte[] b : made.values()) {
            new ClassReader(b).accept(new ClassRemapper(new ClassWriter(0), new Remapper(Opcodes.ASM9) {
                @Override
                public String map(String type) {
                    uses.add(type);
                    return type;
                }
            }), 0);
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                private String above;

                @Override
                public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                    above = superName;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String d, String signature, String[] thrown) {
                    if (!name.startsWith("<") && (access & (Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC)) == 0) overrides.add(above + " " + name + " " + d);
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int op, String owner, String n, String de, boolean i) {
                            uses.add(owner + " " + n + " " + de);
                        }

                        @Override
                        public void visitFieldInsn(int op, String owner, String n, String de) {
                            uses.add(owner + " " + n + " " + de);
                        }
                    };
                }
            }, 0);
        }
        Classes first = game(f.against);
        Map<String, Names> named = new HashMap<>();
        for (String n : f.names) named.put(n, names(f.against, n));
        for (String v : f.versions) {
            Classes c = game(v);
            Classes withOurs = with(c, made);
            for (String u : uses) {
                String[] p = u.split(" ");
                if (!first.all.containsKey(p[0])) continue; // not of the game
                if (!c.all.containsKey(p[0])) missing(f, v, p[0]);
                else if (p.length == 3 && first.home(p[0], p[1] + " " + p[2]) != null && c.home(p[0], p[1] + " " + p[2]) == null) missing(f, v, u);
            }
            for (String o : overrides) {
                String[] p = o.split(" ");
                if (with(first, made).home(p[0], p[1] + " " + p[2]) == null || made.containsKey(p[0]) && first.home(up(made, p[0]), p[1] + " " + p[2]) == null) continue;
                if (withOurs.home(p[0], p[1] + " " + p[2]) == null) missing(f, v, "to override " + o);
            }
            if (v.equals(f.against)) continue;
            for (String n : f.names) {
                Names other = names(v, n);
                for (String u : uses) {
                    String[] p = u.split(" ");
                    if (!first.all.containsKey(p[0])) continue;
                    String a = p.length == 1 ? named.get(n).type(p[0]) : first.named(p[0], p[1], p[2], named.get(n));
                    String b = p.length == 1 ? other.type(p[0]) : c.named(p[0], p[1], p[2], other);
                    if (a != null && !a.equals(b)) missing(f, v, u + " is " + a + " and " + b + " (" + n + ")");
                }
            }
        }
    }

    private static String up(Map<String, byte[]> made, String c) {
        while (made.containsKey(c)) c = new ClassReader(made.get(c)).getSuperName();
        return c;
    }

    private void missing(Family f, String version, String what) {
        wrong++;
        System.err.println(f.against + " in " + version + ": " + what);
    }

    private static Classes with(Classes game, Map<String, byte[]> made) {
        Classes c = new Classes();
        c.all.putAll(game.all);
        made.values().forEach(c::add);
        return c;
    }

    /** A copy with the names of a loader, in a package of its own. */
    private void write(Family f, Map<String, byte[]> made, String kind, String at) throws IOException {
        Names names = names(f.against, kind);
        Remapper inner = Classes.remapper(names, with(game(f.against), made));
        Remapper r = new Remapper(Opcodes.ASM9) {
            @Override
            public String map(String type) {
                return type.startsWith(HOME + "client/") ? at + type.substring(HOME.length()) : inner.map(type);
            }

            @Override
            public String mapMethodName(String owner, String name, String d) {
                return inner.mapMethodName(owner, name, d);
            }

            @Override
            public String mapFieldName(String owner, String name, String d) {
                return inner.mapFieldName(owner, name, d);
            }

            @Override
            public String mapRecordComponentName(String owner, String name, String d) {
                return inner.mapRecordComponentName(owner, name, d);
            }

            @Override
            public String mapInvokeDynamicMethodName(String name, String d) {
                return inner.mapInvokeDynamicMethodName(name, d);
            }
        };
        for (Map.Entry<String, byte[]> e : made.entrySet()) {
            ClassWriter w = new ClassWriter(0);
            new ClassReader(e.getValue()).accept(new ClassRemapper(w, r), 0);
            jar.put(r.map(e.getKey()) + ".class", w.toByteArray());
        }
    }
}
