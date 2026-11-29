package io.github.whosthatdeveloper.catchclash.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every message the mod sends, worked out on the server so that players don't need the mod installed.
 * <p>
 * Messages go out as translatable components with the English text as their fallback: a client with the mod (or a
 * resource pack with these keys) shows its own language, and every other client shows the English. Server owners can
 * change any message in {@code config/catchclash/messages.json}; a changed message is sent with a key no client knows,
 * so everyone sees the server's text. {@code messages-default.json} next to it lists every key and its default.
 */
public final class Lang {

    private static final String DEFAULTS = "/assets/catchclash/lang/en_us.json";
    private static final String CUSTOM_PREFIX = "catchclash.custom.";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Map<String, String> defaults = new HashMap<>();
    private static Map<String, String> custom = new HashMap<>();

    private Lang() {
    }

    /** Reads the defaults from the jar and the server's own messages from {@code configDir/catchclash}. */
    public static void load(Path configDir) {
        defaults = readDefaults();
        Path dir = configDir.resolve(CatchClash.MOD_ID);
        Map<String, String> loaded = new HashMap<>();
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("messages-default.json"), GSON.toJson(new java.util.TreeMap<>(defaults)), StandardCharsets.UTF_8);
            Path file = dir.resolve("messages.json");
            if (!Files.exists(file)) {
                Files.writeString(file, "{\n  \"_comment\": \"Copy any key from messages-default.json here and change its text. /catchclash reload applies it.\"\n}\n",
                        StandardCharsets.UTF_8);
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                json.entrySet().forEach(entry -> {
                    if (!entry.getKey().startsWith("_") && entry.getValue().isJsonPrimitive()) {
                        loaded.put(entry.getKey(), entry.getValue().getAsString());
                    }
                });
            }
        } catch (IOException | RuntimeException e) {
            CatchClash.LOGGER.error("Could not read {}; using the default messages", dir.resolve("messages.json"), e);
        }
        custom = loaded;
        CatchClash.LOGGER.info("Loaded {} messages ({} changed by the server)", defaults.size(), custom.size());
    }

    private static Map<String, String> readDefaults() {
        Map<String, String> out = new LinkedHashMap<>();
        try (InputStream in = Lang.class.getResourceAsStream(DEFAULTS)) {
            if (in == null) {
                CatchClash.LOGGER.error("{} is missing from the jar", DEFAULTS);
                return out;
            }
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            json.entrySet().forEach(entry -> out.put(entry.getKey(), entry.getValue().getAsString()));
        } catch (IOException | RuntimeException e) {
            CatchClash.LOGGER.error("Could not read {}", DEFAULTS, e);
        }
        return out;
    }

    private static boolean has(String key) {
        return custom.containsKey(key) || defaults.containsKey(key);
    }

    public static MutableComponent tr(String key, Object... args) {
        String own = custom.get(key);
        if (own != null) {
            return Component.translatableWithFallback(CUSTOM_PREFIX + key, own, args);
        }
        return Component.translatableWithFallback(key, defaults.getOrDefault(key, key), args);
    }

    /** How many numbered variants {@code prefix.1}, {@code prefix.2}, ... there are, counting the server's own extras. */
    public static int variants(String prefix) {
        int n = 0;
        while (has(prefix + "." + (n + 1))) {
            n++;
        }
        return n;
    }
}
