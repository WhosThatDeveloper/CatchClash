package io.github.whosthatdeveloper.catchclash.contest;

import io.github.whosthatdeveloper.catchclash.core.Lang;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** What a contest ranks players by. */
public enum Metric {
    /** The tallest single catch, in metres: the species' height times its size. */
    SIZE(Kind.BEST),
    /** The best single catch by IV total. */
    IV_TOTAL(Kind.BEST),
    /** The highest-level single catch. */
    LEVEL(Kind.BEST),
    /** How many Pokémon a player catches. */
    CATCHES(Kind.COUNT),
    /** How many different species a player catches. */
    SPECIES(Kind.DISTINCT),
    /** Shinies caught; the first to catch one leads. */
    SHINY(Kind.COUNT);

    /** How catches add up to a score. */
    public enum Kind {
        /** The best single catch is the score. */
        BEST,
        /** Each catch adds one. */
        COUNT,
        /** Each new species adds one. */
        DISTINCT
    }

    public final Kind kind;

    Metric(Kind kind) {
        this.kind = kind;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static Metric byId(String id) {
        for (Metric metric : values()) {
            if (metric.id().equalsIgnoreCase(id.trim()) || metric.id().replace("_", "").equalsIgnoreCase(id.trim())) {
                return metric;
            }
        }
        return null;
    }

    /** The value of one catch, for BEST metrics. */
    public double value(CaughtMon mon) {
        return switch (this) {
            case SIZE -> mon.height();
            case IV_TOTAL -> mon.ivTotal();
            case LEVEL -> mon.level();
            default -> 1;
        };
    }

    /** True if a single catch can be a server record for its species under this metric. */
    public boolean hasSpeciesRecords() {
        return kind == Kind.BEST;
    }

    public Component label() {
        return Lang.tr("catchclash.metric." + id());
    }

    /** A score, written for people: "7.12 m", "142 IVs", "Lv. 54", "12 catches", "9 species", "2 shinies". */
    public Component format(double score) {
        return switch (this) {
            case SIZE -> Lang.tr("catchclash.score.size", String.format(Locale.ROOT, "%.2f", score));
            case IV_TOTAL -> Lang.tr("catchclash.score.iv_total", (int) score);
            case LEVEL -> Lang.tr("catchclash.score.level", (int) score);
            case CATCHES -> Lang.tr(score == 1 ? "catchclash.score.catches.one" : "catchclash.score.catches", (int) score);
            case SPECIES -> Lang.tr(score == 1 ? "catchclash.score.species.one" : "catchclash.score.species", (int) score);
            case SHINY -> Lang.tr(score == 1 ? "catchclash.score.shiny.one" : "catchclash.score.shiny", (int) score);
        };
    }
}
