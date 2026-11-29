package io.github.whosthatdeveloper.catchclash.data;

import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The server's permanent records, saved in {@code <world>/catchclash/records.json}: the best catch of each species,
 * the best winning score of each contest, each player's wins, and the most recent results.
 */
public final class Records {

    /** One record: a score, who set it, when and in which contest. */
    public static final class Mark {
        public double value;
        public String player = "";
        public UUID uuid;
        /** Milliseconds since 1970. */
        public long date;
        public String contest = "";
        public String contestId = "";
        @Nullable
        public CaughtMon mon;
    }

    public static final class PlayerStats {
        public String name = "";
        public int played;
        public int wins;
        public int podiums;
        public int catches;
    }

    public static final class Result {
        public String contestId = "";
        public String contest = "";
        public String metric = "";
        public long date;
        public int players;
        public int catches;
        public List<Mark> top = new ArrayList<>();
    }

    /** species id, then metric id ({@code size}, {@code iv_total}, {@code level}), to its record. */
    public Map<String, Map<String, Mark>> species = new TreeMap<>();
    /** contest id to the best winning score it has had. */
    public Map<String, Mark> contests = new TreeMap<>();
    public Map<UUID, PlayerStats> players = new HashMap<>();
    /** Newest first. */
    public List<Result> history = new ArrayList<>();
    /** Every Pokémon that has ever counted in a contest, newest last, so none can count again. */
    public LinkedHashSet<UUID> counted = new LinkedHashSet<>();

    public static final int MAX_COUNTED = 50_000;

    public void markCounted(UUID pokemon) {
        counted.add(pokemon);
        if (counted.size() > MAX_COUNTED) {
            var it = counted.iterator();
            it.next();
            it.remove();
        }
    }

    public PlayerStats player(UUID uuid, String name) {
        PlayerStats stats = players.computeIfAbsent(uuid, u -> new PlayerStats());
        stats.name = name;
        return stats;
    }

    /** The top players by wins, then podiums. */
    public List<Map.Entry<UUID, PlayerStats>> hallOfFame(int limit) {
        List<Map.Entry<UUID, PlayerStats>> out = new ArrayList<>(players.entrySet());
        out.removeIf(e -> e.getValue().wins == 0 && e.getValue().podiums == 0);
        out.sort((a, b) -> a.getValue().wins != b.getValue().wins ? b.getValue().wins - a.getValue().wins
                : b.getValue().podiums - a.getValue().podiums);
        return out.subList(0, Math.min(limit, out.size()));
    }
}
