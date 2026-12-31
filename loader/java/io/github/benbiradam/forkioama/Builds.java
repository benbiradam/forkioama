package io.github.benbiradam.forkioama;

import io.github.benbiradam.forkioama.core.Inside;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * The jar holds one build of the mod for every version of the game that differs in what the mod needs. Which one belongs to which version stands in builds.txt, which is
 * written when the jar is made: version, names (srg, fabric or mojang), class.
 */
final class Builds {
    private Builds() {}

    /**
     * Starts the right one.
     *
     * @param names what classes and methods are called while this loader runs the game, the first that is there counts
     * @return null when this jar has nothing for that version
     */
    static Inside start(String game, Path config, String... names) {
        try {
            String found = null;
            for (String n : names) if (found == null) found = find(game, n);
            if (found == null) {
                Forkioama.LOG.error("This jar has nothing for Minecraft {}: look for a newer one", game);
                return null;
            }
            Inside inside = (Inside) Class.forName(found, true, Builds.class.getClassLoader()).getConstructor().newInstance();
            inside.start(config);
            Forkioama.LOG.info("Minecraft {}: {}", game, found);
            return inside;
        } catch (ReflectiveOperationException | IOException | LinkageError e) {
            Forkioama.LOG.error("The map cannot be used with Minecraft {}", game, e);
            return null;
        }
    }

    private static String find(String game, String names) throws IOException {
        try (InputStream in = Builds.class.getResourceAsStream("builds.txt")) {
            if (in == null) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null;) {
                String[] p = line.split(" ");
                if (p.length == 3 && p[0].equals(game) && p[1].equals(names)) return p[2];
            }
            return null;
        }
    }
}
