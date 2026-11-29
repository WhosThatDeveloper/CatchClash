package io.github.whosthatdeveloper.catchclash.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * The server config, {@code config/catchclash-server.toml}. It reloads by itself when the file changes. The contests
 * themselves are JSON files in {@code config/catchclash/contests/}.
 */
public final class ClashConfig {

    public static final ModConfigSpec SPEC;

    // Schedule
    public static final ModConfigSpec.EnumValue<ScheduleMode> SCHEDULE_MODE;
    public static final ModConfigSpec.IntValue INTERVAL_MINUTES;
    public static final ModConfigSpec.IntValue FIRST_DELAY_MINUTES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TIMES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SCHEDULED_CONTESTS;
    public static final ModConfigSpec.EnumValue<Order> ORDER;
    public static final ModConfigSpec.IntValue MIN_PLAYERS;
    public static final ModConfigSpec.IntValue WARNING_MINUTES;

    // Display
    public static final ModConfigSpec.BooleanValue BOSSBAR;
    public static final ModConfigSpec.BooleanValue SIDEBAR;
    public static final ModConfigSpec.IntValue SIDEBAR_SIZE;
    public static final ModConfigSpec.BooleanValue ACTION_BAR;
    public static final ModConfigSpec.BooleanValue TITLES;
    public static final ModConfigSpec.BooleanValue SOUNDS;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_HALFWAY;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_FINAL_MINUTE;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_LEAD_CHANGES;
    public static final ModConfigSpec.IntValue RESULTS_SIZE;

    // Rules
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SPECIES_BLACKLIST;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DIMENSION_BLACKLIST;
    public static final ModConfigSpec.BooleanValue COUNT_LEGENDARIES;
    public static final ModConfigSpec.BooleanValue COUNT_CREATIVE;

    // Rewards
    public static final ModConfigSpec.BooleanValue QUEUE_OFFLINE_REWARDS;

    // Records
    public static final ModConfigSpec.BooleanValue RECORDS;
    public static final ModConfigSpec.BooleanValue ANNOUNCE_RECORDS;
    public static final ModConfigSpec.IntValue HISTORY_SIZE;

    public enum ScheduleMode {
        /** Contests only start by command. */
        OFF,
        /** One every interval_minutes while enough players are online. */
        INTERVAL,
        /** At the listed times of day, server time. */
        TIMES
    }

    public enum Order {
        RANDOM, ROTATE
    }

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("When contests start by themselves. /catchclash start <contest> [duration] always works.").push("schedule");
        SCHEDULE_MODE = builder
                .comment("OFF: by command only. INTERVAL: every interval_minutes. TIMES: at the times of day in 'times'.")
                .defineEnum("mode", ScheduleMode.INTERVAL);
        INTERVAL_MINUTES = builder
                .comment("INTERVAL: minutes from the end of one contest to the start of the next.")
                .defineInRange("interval_minutes", 90, 5, 7 * 24 * 60);
        FIRST_DELAY_MINUTES = builder
                .comment("INTERVAL: minutes after the server starts before the first contest.")
                .defineInRange("first_delay_minutes", 30, 1, 7 * 24 * 60);
        TIMES = builder
                .comment("TIMES: when to start, as HH:mm in the server's time zone, e.g. [\"18:00\", \"21:30\"].")
                .defineListAllowEmpty("times", List.of("18:00", "21:00"), () -> "20:00", ClashConfig::isTime);
        SCHEDULED_CONTESTS = builder
                .comment("Which contests the schedule picks from, by file name without .json. Empty: every contest file",
                        "that has \"scheduled\": true.")
                .defineListAllowEmpty("contests", List.of(), () -> "biggest", o -> o instanceof String);
        ORDER = builder
                .comment("RANDOM: a random contest each time, never the same twice in a row. ROTATE: in turn.")
                .defineEnum("order", Order.RANDOM);
        MIN_PLAYERS = builder
                .comment("A scheduled contest only starts with at least this many players online. It is skipped otherwise.")
                .defineInRange("min_players", 2, 1, 1000);
        WARNING_MINUTES = builder
                .comment("Announce a scheduled contest this many minutes before it starts. 0: no warning.")
                .defineInRange("warning_minutes", 5, 0, 60);
        builder.pop();

        builder.comment("What players see during a contest. All of it is sent by the server; players install nothing.").push("display");
        BOSSBAR = builder.comment("A boss bar with the contest, the time left and the leader.").define("bossbar", true);
        SIDEBAR = builder
                .comment("The live leaderboard in the sidebar, with the player's own place. Players can hide it with",
                        "/catchclash hide. Turn it off if another mod already uses the sidebar.")
                .define("sidebar", true);
        SIDEBAR_SIZE = builder.comment("How many places the sidebar shows.").defineInRange("sidebar_size", 5, 1, 10);
        ACTION_BAR = builder
                .comment("After each catch, tell the player in the action bar whether it counted and where they stand.")
                .define("action_bar", true);
        TITLES = builder.comment("Big on-screen titles when a contest starts and for the winner.").define("titles", true);
        SOUNDS = builder.comment("Vanilla sounds at the start, the final minute and the end.").define("sounds", true);
        ANNOUNCE_HALFWAY = builder.comment("Announce the top three halfway through.").define("announce_halfway", true);
        ANNOUNCE_FINAL_MINUTE = builder.comment("Announce when one minute is left.").define("announce_final_minute", true);
        ANNOUNCE_LEAD_CHANGES = builder.comment("Announce in chat whenever someone takes first place.").define("announce_lead_changes", true);
        RESULTS_SIZE = builder.comment("How many places the results broadcast lists.").defineInRange("results_size", 5, 1, 20);
        builder.pop();

        builder.comment("What counts. Only wild Pokémon caught with a thrown ball during a contest ever count: never",
                "Pokémon given by command, traded, hatched, revived, starters, raid catches, or a Pokémon counted before.").push("rules");
        SPECIES_BLACKLIST = builder
                .comment("Species that never count in any contest, as lower-case ids, e.g. [\"ditto\"].")
                .defineListAllowEmpty("species_blacklist", List.of(), () -> "ditto", o -> o instanceof String);
        DIMENSION_BLACKLIST = builder
                .comment("Dimensions where catches don't count, e.g. [\"minecraft:the_end\"].")
                .defineListAllowEmpty("dimension_blacklist", List.of(), () -> "minecraft:the_end", o -> o instanceof String);
        COUNT_LEGENDARIES = builder
                .comment("Whether legendary, mythical and Ultra Beast catches count. A contest file can't override this.")
                .define("count_legendaries", true);
        COUNT_CREATIVE = builder.comment("Whether catches by players in creative mode count.").define("count_creative", false);
        builder.pop();

        builder.push("rewards");
        QUEUE_OFFLINE_REWARDS = builder
                .comment("Rewards for a player who left before the end run when they next join. False: they are skipped.")
                .define("queue_offline_rewards", true);
        builder.pop();

        builder.comment("Permanent server records, kept in the world folder (catchclash/records.json).").push("records");
        RECORDS = builder.comment("Keep records of the best catch of each species and the best score of each contest.").define("enabled", true);
        ANNOUNCE_RECORDS = builder.comment("Announce new records in chat as they happen.").define("announce", true);
        HISTORY_SIZE = builder.comment("How many past contests /catchclash history remembers.").defineInRange("history_size", 20, 0, 200);
        builder.pop();

        SPEC = builder.build();
    }

    private ClashConfig() {
    }

    private static boolean isTime(Object o) {
        if (!(o instanceof String s)) {
            return false;
        }
        try {
            LocalTime.parse(s.trim());
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    /** Reads a value, or its default when the config isn't loaded yet (before a world is open). */
    public static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }
}
