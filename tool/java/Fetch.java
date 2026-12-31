import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * One version of the game in a folder, from where everybody gets it: the game and its names from Mojang, the names Fabric and Forge use from those. None of it goes into
 * the jar of the mod.
 */
final class Fetch {
    private static final HttpClient WEB = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(30)).build();
    private static JsonObject versions;

    private Fetch() {}

    static void game(String version, Path to, Path libraries) throws IOException {
        Path about = to.resolve("version.json");
        if (!Files.exists(about)) {
            synchronized (Fetch.class) {
                if (versions == null) versions = JsonParser.parseString(new String(read("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))).getAsJsonObject();
            }
            for (JsonElement v : versions.getAsJsonArray("versions")) {
                JsonObject o = v.getAsJsonObject();
                if (o.get("id").getAsString().equals(version)) file(o.get("url").getAsString(), about);
            }
        }
        JsonObject json = JsonParser.parseString(Files.readString(about)).getAsJsonObject();
        JsonObject downloads = json.getAsJsonObject("downloads");
        file(downloads.getAsJsonObject("client").get("url").getAsString(), to.resolve("client.jar"));
        boolean plain = !downloads.has("client_mappings"); // since 26.1 the game comes with its own names
        if (!plain) file(downloads.getAsJsonObject("client_mappings").get("url").getAsString(), to.resolve("mappings.txt"));
        if (!plain) file("https://maven.fabricmc.net/net/fabricmc/intermediary/" + version + "/intermediary-" + version + "-v2.jar", to.resolve("intermediary.jar"));
        if (Everywhere.order(version).compareTo(Everywhere.order("1.20.5")) < 0) file("https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_config/" + version + "/mcp_config-" + version + ".zip", to.resolve("mcp.zip"));
        List<String> all = new ArrayList<>();
        for (JsonElement l : json.getAsJsonArray("libraries")) {
            JsonObject d = l.getAsJsonObject().getAsJsonObject("downloads");
            if (d == null || !d.has("artifact")) continue;
            JsonObject a = d.getAsJsonObject("artifact");
            String path = a.get("path").getAsString();
            if (path.contains("natives") || path.contains("java-objc-bridge")) continue;
            file(a.get("url").getAsString(), libraries.resolve(path));
            all.add(path);
        }
        Files.write(to.resolve("libraries.txt"), all);
    }

    private static void file(String from, Path to) throws IOException {
        if (Files.exists(to)) return;
        Files.createDirectories(to.getParent());
        Path part = Files.createTempFile(to.getParent(), "part", "");
        Files.write(part, read(from));
        Files.move(part, to, StandardCopyOption.ATOMIC_MOVE); // versions share libraries and fetch them at the same time
    }

    /** Servers are busy at times and ask to come back later. */
    private static byte[] read(String from) throws IOException {
        IOException last = null;
        for (int i = 0; i < 7; i++) {
            try {
                if (i > 0) Thread.sleep(2000L << i);
                HttpResponse<byte[]> r = WEB.send(HttpRequest.newBuilder(URI.create(from)).timeout(Duration.ofMinutes(5)).header("User-Agent", "forkioama-build").build(), HttpResponse.BodyHandlers.ofByteArray());
                if (r.statusCode() == 200) return r.body();
                last = new IOException(r.statusCode() + " " + from);
                if (r.statusCode() == 404) break;
            } catch (IOException e) {
                last = e;
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
        throw last;
    }
}
