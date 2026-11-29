package io.github.whosthatdeveloper.catchclash.contest;

import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One player's standing in a running contest. Saved as JSON with the contest if the server stops mid-way. */
public final class Entry {

    public UUID player;
    public String name;
    public double score;
    /** When the current score was reached, in milliseconds since the contest started: the earlier, the higher on ties. */
    public long reachedAt;
    /** Every catch that counted. */
    public int catches;
    /** The different species caught, in the order caught. */
    public List<String> species = new ArrayList<>();
    /** The catch the hover card shows: the best one, the first shiny, or the latest one for counting contests. */
    @Nullable
    public CaughtMon best;
    public long bestAt;

    public Entry(UUID player, String name) {
        this.player = player;
        this.name = name;
    }

    /** Adds a catch. Returns true if the score went up. */
    public boolean add(Metric metric, CaughtMon mon, long at) {
        catches++;
        boolean newSpecies = !species.contains(mon.species());
        if (newSpecies) {
            species.add(mon.species());
        }
        double before = score;
        switch (metric.kind) {
            case BEST -> {
                double value = metric.value(mon);
                if (best == null || value > score) {
                    score = value;
                    best = mon;
                    bestAt = at;
                }
            }
            case COUNT -> {
                score++;
                if (metric != Metric.SHINY || best == null) {
                    best = mon;
                    bestAt = at;
                }
            }
            case DISTINCT -> {
                if (newSpecies) {
                    score++;
                    best = mon;
                    bestAt = at;
                }
            }
        }
        if (score > before || (best == mon && before == 0)) {
            reachedAt = at;
            return true;
        }
        return false;
    }
}
