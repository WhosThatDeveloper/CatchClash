package io.github.whosthatdeveloper.catchclash.contest;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A contest that is running. Times are kept as "milliseconds into the contest", so a contest that was running when the
 * server stopped carries on from where it was when the server is back.
 */
public final class Contest {

    public static final Comparator<Entry> ORDER = Comparator.<Entry>comparingDouble(e -> -e.score).thenComparingLong(e -> e.reachedAt);

    public final ContestDef def;
    public long durationMillis;
    /** How far in it is. Moves on with the wall clock while the server runs. */
    public long elapsedMillis;
    public final Map<UUID, Entry> entries = new HashMap<>();
    /** Every Pokémon that has counted, so the same Pokémon can never count twice. */
    public final Set<UUID> counted = new HashSet<>();
    public int totalCatches;
    public boolean halfwayDone;
    public boolean finalMinuteDone;
    @Nullable
    public UUID leader;
    /** Who started it: a player's name, "the schedule" or "the console". */
    public String startedBy = "";

    public Contest(ContestDef def, long durationMillis) {
        this.def = def;
        this.durationMillis = durationMillis;
    }

    public long remaining() {
        return Math.max(0, durationMillis - elapsedMillis);
    }

    public boolean over() {
        return elapsedMillis >= durationMillis;
    }

    /** Everyone with a score, best first. Ties go to whoever got there first. */
    public List<Entry> ranking() {
        List<Entry> out = new ArrayList<>();
        for (Entry e : entries.values()) {
            if (e.score > 0) {
                out.add(e);
            }
        }
        out.sort(ORDER);
        return out;
    }

    /** 1-based place, or 0 if the player hasn't scored. */
    public int placeOf(UUID player) {
        List<Entry> ranking = ranking();
        for (int i = 0; i < ranking.size(); i++) {
            if (ranking.get(i).player.equals(player)) {
                return i + 1;
            }
        }
        return 0;
    }
}
