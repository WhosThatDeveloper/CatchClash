package io.github.whosthatdeveloper.catchclash.contest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.whosthatdeveloper.catchclash.CatchClash;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The contest files in {@code config/catchclash/contests/}. The first time the folder is missing it is filled with the
 * built-in contests; after that the server's own files are the only ones, so deleting a file removes that contest.
 */
public final class Contests {

    /** The built-in contests, copied out of the jar on first start. */
    private static final List<String> DEFAULTS = List.of("biggest", "big_splash", "top_ivs", "water_rush", "dex_dash", "shiny_showdown");
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Map<String, ContestDef> loaded = new TreeMap<>();
    private static final List<String> PROBLEMS = new ArrayList<>();

    private Contests() {
    }

    public static Path folder(Path configDir) {
        return configDir.resolve(CatchClash.MOD_ID).resolve("contests");
    }

    /** Reads every contest file. Returns the problems found, one line each, so /catchclash reload can show them. */
    public static List<String> load(Path configDir) {
        Path dir = folder(configDir);
        PROBLEMS.clear();
        Map<String, ContestDef> out = new TreeMap<>();
        try {
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
                for (String id : DEFAULTS) {
                    try (InputStream in = Contests.class.getResourceAsStream("/catchclash/contests/" + id + ".json")) {
                        if (in != null) {
                            Files.copy(in, dir.resolve(id + ".json"));
                        }
                    }
                }
                CatchClash.LOGGER.info("Wrote the built-in contests to {}", dir);
            }
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.json")) {
                for (Path file : files) {
                    String fileName = file.getFileName().toString();
                    String id = fileName.substring(0, fileName.length() - 5).toLowerCase(Locale.ROOT);
                    if (!id.matches("[a-z0-9_\\-]+")) {
                        PROBLEMS.add(fileName + ": file names may only use a-z, 0-9, _ and -");
                        continue;
                    }
                    List<String> problems = new ArrayList<>();
                    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        out.put(id, ContestDef.parse(id, json, problems));
                    } catch (IOException | RuntimeException e) {
                        PROBLEMS.add(fileName + ": " + e.getMessage());
                        continue;
                    }
                    problems.forEach(p -> PROBLEMS.add(fileName + ": " + p));
                }
            }
        } catch (IOException e) {
            PROBLEMS.add("could not read " + dir + ": " + e.getMessage());
        }
        loaded = out;
        PROBLEMS.forEach(p -> CatchClash.LOGGER.warn("Contest file problem: {}", p));
        CatchClash.LOGGER.info("Loaded {} contests: {}", out.size(), String.join(", ", out.keySet()));
        return List.copyOf(PROBLEMS);
    }

    public static Collection<ContestDef> all() {
        return loaded.values();
    }

    public static ContestDef get(String id) {
        return loaded.get(id.toLowerCase(Locale.ROOT));
    }

    public static List<String> ids() {
        return List.copyOf(loaded.keySet());
    }
}
