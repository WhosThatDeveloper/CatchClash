package io.github.whosthatdeveloper.catchclash.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.contest.Entry;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reads and writes the JSON files in {@code <world>/catchclash/}: {@code records.json} (permanent) and
 * {@code state.json} (a contest that was running when the server stopped, rewards waiting for offline players, and
 * who has hidden the sidebar). Files are written to a temporary file first, so a crash never leaves half a file.
 */
public final class Store {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** Everything that isn't a record. */
    public static final class State {
        @Nullable
        public Running running;
        public Map<UUID, List<String>> pendingRewards = new HashMap<>();
        public Map<UUID, String> pendingFrom = new HashMap<>();
        public List<UUID> hidden = new ArrayList<>();
        @Nullable
        public String lastScheduled;
        public int rotate;
    }

    public static final class Running {
        public String contest = "";
        public long duration;
        public long elapsed;
        public List<Entry> entries = new ArrayList<>();
        public List<UUID> counted = new ArrayList<>();
        public int totalCatches;
        public boolean halfwayDone;
        public boolean finalMinuteDone;
        @Nullable
        public UUID leader;
        public String startedBy = "";
    }

    private Store() {
    }

    public static <T> T read(Path file, Class<T> type, T fallback) {
        if (!Files.exists(file)) {
            return fallback;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            T value = GSON.fromJson(reader, type);
            return value != null ? value : fallback;
        } catch (IOException | RuntimeException e) {
            CatchClash.LOGGER.error("Could not read {}; keeping a copy as {}.broken and starting fresh", file, file.getFileName(), e);
            try {
                Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Nothing more to do.
            }
            return fallback;
        }
    }

    public static void write(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(value), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            CatchClash.LOGGER.error("Could not save {}", file, e);
        }
    }
}
