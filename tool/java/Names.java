import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;

/** What the classes, methods and fields of one version of the game are called: by Mojang, in the game as it is sold, and with Forge or Fabric. */
final class Names {
    /** Class to class. */
    final Map<String, String> classes = new HashMap<>();
    /** "class name descriptor" to name, fields and methods alike. */
    final Map<String, String> members = new HashMap<>();

    String type(String name) {
        return classes.getOrDefault(name, name);
    }

    String descriptor(String d) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            out.append(c);
            if (c != 'L') continue;
            int end = d.indexOf(';', i);
            out.append(type(d.substring(i + 1, end)));
            i = end - 1;
        }
        return out.toString();
    }

    /** The same table the other way round. */
    Names back() {
        Names b = new Names();
        classes.forEach((from, to) -> b.classes.put(to, from));
        members.forEach((k, to) -> {
            String[] p = k.split(" ");
            b.members.put(type(p[0]) + " " + to + " " + descriptor(p[2]), p[1]);
        });
        return b;
    }

    /** First this one, then the other. What the other has no name for is left out: it is only another's method once more, found there. */
    Names then(Names next) {
        Names n = new Names();
        classes.forEach((from, to) -> n.classes.put(from, next.type(to)));
        members.forEach((k, to) -> {
            String[] p = k.split(" ");
            String far = next.members.get(type(p[0]) + " " + to + " " + descriptor(p[2]));
            if (far != null) n.members.put(k, far);
        });
        return n;
    }

    private static final Map<String, String> SHORT = Map.of("void", "V", "int", "I", "long", "J", "float", "F", "double", "D", "boolean", "Z", "byte", "B", "short", "S", "char", "C");

    /** Mojang's own table (ProGuard's format): from their names to those in the jar. */
    static Names mojang(Path file) throws IOException {
        Names n = new Names();
        String[] owner = {null};
        for (int pass = 0; pass < 2; pass++) { // descriptors need all classes first
            for (String line : Files.readAllLines(file)) {
                if (line.startsWith("#")) continue;
                int arrow = line.indexOf(" -> ");
                if (!line.startsWith(" ")) {
                    owner[0] = line.substring(0, arrow).replace('.', '/');
                    n.classes.put(owner[0], line.substring(arrow + 4, line.length() - 1).replace('.', '/'));
                    continue;
                }
                if (pass == 0) continue;
                String what = line.substring(0, arrow).trim().replaceAll("^\\d+:\\d+:", "").replaceAll(":\\d+:\\d+$", "");
                int space = what.indexOf(' ');
                String type = plain(what.substring(0, space));
                String name = what.substring(space + 1);
                int open = name.indexOf('(');
                if (open >= 0) {
                    StringBuilder d = new StringBuilder("(");
                    String in = name.substring(open + 1, name.length() - 1);
                    if (!in.isEmpty()) for (String a : in.split(",")) d.append(plain(a));
                    type = d.append(')').append(type).toString();
                    name = name.substring(0, open);
                }
                n.members.put(owner[0] + " " + name + " " + type, line.substring(arrow + 4));
            }
        }
        return n;
    }

    private static String plain(String type) {
        StringBuilder d = new StringBuilder();
        while (type.endsWith("[]")) {
            type = type.substring(0, type.length() - 2);
            d.append('[');
        }
        return d.append(SHORT.containsKey(type) ? SHORT.get(type) : "L" + type.replace('.', '/') + ";").toString();
    }

    /**
     * Forge's table: only the members have other names while the game runs, the classes have Mojang's.
     *
     * @param sold which fields there are and of which type, as this table does not tell: "class name" to descriptor
     */
    static Names forge(Path zip, Map<String, String> sold) throws IOException {
        Names n = new Names();
        try (ZipFile z = new ZipFile(zip.toFile())) {
            String owner = null;
            for (String line : lines(z, "config/joined.tsrg")) {
                if (line.startsWith("tsrg2") || line.startsWith("\t\t")) continue;
                String[] p = line.trim().split(" ");
                if (!line.startsWith("\t")) owner = p[0];
                else if (p[1].startsWith("(")) n.members.put(owner + " " + p[0] + " " + p[1], p[2]);
                else if (sold.containsKey(owner + " " + p[0])) n.members.put(owner + " " + p[0] + " " + sold.get(owner + " " + p[0]), p[1]);
            }
        }
        return n;
    }

    /** Fabric's table, tiny version 2. */
    static Names fabric(Path jar) throws IOException {
        Names n = new Names();
        try (ZipFile z = new ZipFile(jar.toFile())) {
            String owner = null;
            for (String line : lines(z, "mappings/mappings.tiny")) {
                String[] p = line.split("\t");
                if (p[0].equals("c")) n.classes.put(owner = p[1], p[2]);
                else if (p[0].isEmpty() && p.length > 4 && (p[1].equals("m") || p[1].equals("f"))) n.members.put(owner + " " + p[3] + " " + p[2], p[4]);
            }
        }
        return n;
    }

    private static Iterable<String> lines(ZipFile z, String name) throws IOException {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(z.getInputStream(z.getEntry(name)), StandardCharsets.UTF_8))) {
            return r.lines().toList();
        }
    }
}
