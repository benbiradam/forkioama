package io.github.benbiradam.forkioama.core;

import java.io.DataInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the game's binary data format into plain Java: a compound becomes a map, a list a list, arrays stay arrays, numbers are numbers.
 * So the files of the game and of other map mods can be read, and tested, without the game.
 */
public final class Nbt {
    private static final int DEEPEST = 64;

    private Nbt() {}

    /** A whole file: one compound, whose own name does not matter. */
    public static Map<String, Object> read(DataInput in) throws IOException {
        int kind = in.readByte();
        if (kind == 0) return Map.of();
        if (kind != 10) throw new IOException("not a compound but " + kind);
        in.readUTF();
        return compound(in, 0);
    }

    private static Map<String, Object> compound(DataInput in, int deep) throws IOException {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int kind; (kind = in.readByte()) != 0; ) {
            String name = in.readUTF();
            out.put(name, value(in, kind, deep + 1));
        }
        return out;
    }

    private static Object value(DataInput in, int kind, int deep) throws IOException {
        if (deep > DEEPEST) throw new IOException("too deep");
        return switch (kind) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> {
                byte[] b = new byte[length(in)];
                in.readFully(b);
                yield b;
            }
            case 8 -> in.readUTF();
            case 9 -> {
                int of = in.readByte();
                int n = length(in);
                List<Object> list = new ArrayList<>(Math.min(n, 1024));
                if (of != 0) for (int i = 0; i < n; i++) list.add(value(in, of, deep + 1));
                yield list;
            }
            case 10 -> compound(in, deep);
            case 11 -> {
                int[] a = new int[length(in)];
                for (int i = 0; i < a.length; i++) a[i] = in.readInt();
                yield a;
            }
            case 12 -> {
                long[] a = new long[length(in)];
                for (int i = 0; i < a.length; i++) a[i] = in.readLong();
                yield a;
            }
            default -> throw new IOException("unknown kind " + kind);
        };
    }

    private static int length(DataInput in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > 1 << 24) throw new IOException("odd length " + n);
        return n;
    }

    /** The compound of that name, empty when there is none. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> map(Map<String, Object> in, String name) {
        return in.get(name) instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    public static List<?> list(Map<String, Object> in, String name) {
        return in.get(name) instanceof List<?> l ? l : List.of();
    }

    public static int number(Map<String, Object> in, String name, int otherwise) {
        return in.get(name) instanceof Number n ? n.intValue() : otherwise;
    }

    public static String text(Map<String, Object> in, String name, String otherwise) {
        return in.get(name) instanceof String s ? s : otherwise;
    }
}
