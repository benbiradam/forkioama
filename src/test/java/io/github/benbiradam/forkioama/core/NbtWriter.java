package io.github.benbiradam.forkioama.core;

import java.io.DataOutput;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/** Writes what {@link Nbt} reads, for the tests. */
final class NbtWriter {
    private NbtWriter() {}

    static void write(DataOutput out, Map<String, ?> all) throws IOException {
        out.writeByte(10);
        out.writeUTF("");
        value(out, all);
    }

    private static int kind(Object o) {
        if (o instanceof Byte) return 1;
        if (o instanceof Integer) return 3;
        if (o instanceof String) return 8;
        if (o instanceof List) return 9;
        if (o instanceof Map) return 10;
        if (o instanceof long[]) return 12;
        throw new IllegalArgumentException(String.valueOf(o));
    }

    private static void value(DataOutput out, Object o) throws IOException {
        if (o instanceof Byte b) out.writeByte(b);
        else if (o instanceof Integer i) out.writeInt(i);
        else if (o instanceof String s) out.writeUTF(s);
        else if (o instanceof long[] a) {
            out.writeInt(a.length);
            for (long l : a) out.writeLong(l);
        } else if (o instanceof List<?> l) {
            out.writeByte(l.isEmpty() ? 0 : kind(l.get(0)));
            out.writeInt(l.size());
            for (Object e : l) value(out, e);
        } else if (o instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.writeByte(kind(e.getValue()));
                out.writeUTF((String) e.getKey());
                value(out, e.getValue());
            }
            out.writeByte(0);
        }
    }
}
