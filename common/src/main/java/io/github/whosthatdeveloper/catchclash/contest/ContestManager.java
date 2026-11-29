package io.github.whosthatdeveloper.catchclash.contest;

import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.config.ClashConfig;
import io.github.whosthatdeveloper.catchclash.core.Lang;
import io.github.whosthatdeveloper.catchclash.data.Records;
import io.github.whosthatdeveloper.catchclash.data.Store;
import io.github.whosthatdeveloper.catchclash.display.Cards;
import io.github.whosthatdeveloper.catchclash.display.Hud;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Perms;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Runs the contests: starts and ends them, counts catches, keeps the display up to date, hands out rewards, keeps the
 * records and follows the schedule. Everything runs on the server thread.
 */
public final class ContestManager {

    private static final long AUTOSAVE_MILLIS = 5 * 60_000L;
    private static final Random RANDOM = new Random();

    @Nullable
    private static MinecraftServer server;
    private static Path configDir = Path.of("config");
    @Nullable
    private static Path dataDir;
    @Nullable
    private static Contest active;
    private static Records records = new Records();
    private static Store.State state = new Store.State();

    private static long lastTick;
    private static long lastSave;
    private static int ticks;
    private static boolean dirty;

    // Schedule
    private static long nextAt = -1;
    @Nullable
    private static ContestDef nextDef;
    private static boolean warned;

    private ContestManager() {
    }

    // Lifecycle

    /** Called once by the loader, before any world starts. */
    public static void init(Path config) {
        configDir = config;
        Lang.load(configDir);
    }

    public static void serverStarted(MinecraftServer s) {
        server = s;
        dataDir = s.getWorldPath(LevelResource.ROOT).resolve(CatchClash.MOD_ID);
        Lang.load(configDir);
        Contests.load(configDir);
        records = Store.read(dataDir.resolve("records.json"), Records.class, new Records());
        state = Store.read(dataDir.resolve("state.json"), Store.State.class, new Store.State());
        Hud.hidden.clear();
        Hud.hidden.addAll(state.hidden);
        resume();
        lastTick = System.currentTimeMillis();
        lastSave = lastTick;
        nextAt = -1;
        plan(true);
    }

    public static void serverStopping(MinecraftServer s) {
        save();
        Hud.clear(s);
        active = null;
        server = null;
        nextAt = -1;
    }

    private static void resume() {
        Store.Running running = state.running;
        state.running = null;
        if (running == null) {
            return;
        }
        ContestDef def = Contests.get(running.contest);
        if (def == null) {
            CatchClash.LOGGER.warn("A {} contest was running, but its file is gone; dropping it", running.contest);
            return;
        }
        Contest contest = new Contest(def, running.duration);
        contest.elapsedMillis = running.elapsed;
        running.entries.forEach(e -> contest.entries.put(e.player, e));
        contest.counted.addAll(running.counted);
        contest.totalCatches = running.totalCatches;
        contest.halfwayDone = running.halfwayDone;
        contest.finalMinuteDone = running.finalMinuteDone;
        contest.leader = running.leader;
        contest.startedBy = running.startedBy;
        active = contest;
        CatchClash.LOGGER.info("Resuming {} with {} left", def.name(), Style.duration(contest.remaining()));
    }

    public static void save() {
        if (dataDir == null) {
            return;
        }
        state.hidden = new ArrayList<>(Hud.hidden);
        state.running = null;
        if (active != null) {
            Store.Running running = new Store.Running();
            running.contest = active.def.id();
            running.duration = active.durationMillis;
            running.elapsed = active.elapsedMillis;
            running.entries = new ArrayList<>(active.entries.values());
            running.counted = new ArrayList<>(active.counted);
            running.totalCatches = active.totalCatches;
            running.halfwayDone = active.halfwayDone;
            running.finalMinuteDone = active.finalMinuteDone;
            running.leader = active.leader;
            running.startedBy = active.startedBy;
            state.running = running;
        }
        Store.write(dataDir.resolve("state.json"), state);
        Store.write(dataDir.resolve("records.json"), records);
        dirty = false;
    }

    /** Re-reads the contest files and messages. A running contest keeps the rules it started with. */
    public static List<String> reload() {
        Lang.load(configDir);
        List<String> problems = Contests.load(configDir);
        plan(false);
        return problems;
    }

    // Accessors for the command

    @Nullable
    public static Contest active() {
        return active;
    }

    public static Records records() {
        return records;
    }

    public static long nextAt() {
        return nextAt;
    }

    @Nullable
    public static ContestDef nextDef() {
        return nextDef;
    }

    public static void markDirty() {
        dirty = true;
    }

    // Ticking

    /** Called by the loader at the end of every server tick. */
    public static void tick(MinecraftServer s) {
        long now = System.currentTimeMillis();
        // Wall-clock time, so lag doesn't stretch a contest; a long pause (a debugger, a suspended host) counts as 5 s.
        long dt = Math.max(0, Math.min(5_000, now - lastTick));
        lastTick = now;
        if (++ticks % 20 != 0 && (active == null || !active.over())) {
            if (active != null) {
                active.elapsedMillis += dt;
            }
            return;
        }
        if (active != null) {
            active.elapsedMillis += dt;
            Contest contest = active;
            if (contest.over()) {
                end(true);
            } else {
                milestones(s, contest);
                Hud.update(s, contest);
            }
        }
        schedule(s, now);
        if (now - lastSave > AUTOSAVE_MILLIS || (dirty && now - lastSave > 10_000)) {
            lastSave = now;
            save();
        }
    }

    private static void milestones(MinecraftServer s, Contest contest) {
        if (!contest.halfwayDone && contest.elapsedMillis * 2 >= contest.durationMillis && contest.durationMillis >= 4 * 60_000L) {
            contest.halfwayDone = true;
            if (ClashConfig.get(ClashConfig.ANNOUNCE_HALFWAY)) {
                List<Entry> ranking = contest.ranking();
                MutableComponent msg = prefix().append(Lang.tr("catchclash.halfway", name(contest.def),
                        Style.text(Style.duration(contest.remaining()), Style.TEXT)).withColor(Style.TEXT));
                broadcast(s, msg);
                for (int i = 0; i < Math.min(3, ranking.size()); i++) {
                    broadcast(s, placeLine(contest, ranking.get(i), i + 1));
                }
            }
        }
        if (!contest.finalMinuteDone && contest.remaining() <= 60_000 && contest.durationMillis > 2 * 60_000L) {
            contest.finalMinuteDone = true;
            if (ClashConfig.get(ClashConfig.ANNOUNCE_FINAL_MINUTE)) {
                broadcast(s, prefix().append(Lang.tr("catchclash.final_minute", name(contest.def)).withColor(Style.BAD)));
                sound(s, SoundEvents.NOTE_BLOCK_BELL.value(), 1.0f, 0.8f);
            }
        }
    }

    // Starting and ending

    /** Starts a contest. Returns why it can't, or null if it started. */
    @Nullable
    public static Component start(ContestDef def, long duration, String startedBy) {
        MinecraftServer s = server;
        if (s == null) {
            return Lang.tr("catchclash.error.no_server");
        }
        if (active != null) {
            return Lang.tr("catchclash.error.already_running", name(active.def));
        }
        if (Platforms.get() == null) {
            return Lang.tr("catchclash.error.no_platform");
        }
        Contest contest = new Contest(def, duration);
        contest.startedBy = startedBy;
        active = contest;
        warned = false;
        nextDef = null;
        dirty = true;

        broadcast(s, Component.literal(" "));
        broadcast(s, Component.empty().append(Style.text("⚔ ", Style.ACCENT_DARK))
                .append(Lang.tr("catchclash.start.header").withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT))
                .append(Style.text(" ⚔  ", Style.ACCENT_DARK))
                .append(Component.literal(def.name()).withStyle(ChatFormatting.BOLD).withColor(Style.TEXT)));
        if (!def.description().isEmpty()) {
            broadcast(s, Component.literal(" ").append(Style.text(def.description(), Style.TEXT)));
        }
        MutableComponent goal = Component.literal(" ").append(Lang.tr("catchclash.start.goal", def.metric().label().copy().withColor(Style.ACCENT)).withColor(Style.MUTED));
        Component filter = def.filterText();
        if (filter != null) {
            goal.append(Style.text(" · ", Style.MUTED)).append(filter.copy().withColor(Style.TEXT));
        }
        goal.append(Style.text(" · ", Style.MUTED)).append(Style.text(Style.duration(duration), Style.TEXT));
        broadcast(s, goal);
        Component rewards = rewardSummary(def);
        if (rewards != null) {
            broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.start.rewards", rewards).withColor(Style.MUTED)));
        }
        broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.start.how").withColor(Style.MUTED))
                .append(Component.literal(" ")).append(button("catchclash.button.status", "/catchclash")));
        broadcast(s, Component.literal(" "));
        if (ClashConfig.get(ClashConfig.TITLES)) {
            title(s, null, Lang.tr("catchclash.title.start").withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT),
                    Component.literal(def.name()).withColor(Style.TEXT));
        }
        sound(s, SoundEvents.BELL_BLOCK, 1.0f, 1.0f);
        CatchClash.LOGGER.info("{} started {} for {}", startedBy, def.id(), Style.duration(duration));
        Hud.update(s, contest);
        return null;
    }

    /** Ends the running contest. With {@code award} false it is cancelled: no results, rewards or records. */
    public static boolean end(boolean award) {
        MinecraftServer s = server;
        Contest contest = active;
        if (s == null || contest == null) {
            return false;
        }
        active = null;
        Hud.clear(s);
        if (!award) {
            broadcast(s, prefix().append(Lang.tr("catchclash.cancelled", name(contest.def)).withColor(Style.MUTED)));
        } else {
            results(s, contest);
        }
        dirty = true;
        save();
        plan(false);
        return true;
    }

    private static void results(MinecraftServer s, Contest contest) {
        ContestDef def = contest.def;
        List<Entry> ranking = contest.ranking();
        long now = System.currentTimeMillis();

        broadcast(s, Component.literal(" "));
        broadcast(s, Component.empty().append(Style.text("⚔ ", Style.ACCENT_DARK))
                .append(Component.literal(def.name()).withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT))
                .append(Style.text(" · ", Style.MUTED))
                .append(Lang.tr("catchclash.results.header").withStyle(ChatFormatting.BOLD).withColor(Style.TEXT))
                .append(Style.text(" ⚔", Style.ACCENT_DARK)));
        if (ranking.isEmpty()) {
            broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.results.nobody").withColor(Style.MUTED)));
            broadcast(s, Component.literal(" "));
            sound(s, SoundEvents.NOTE_BLOCK_BASS.value(), 1.0f, 0.7f);
            return;
        }
        int shown = Math.min(ranking.size(), ClashConfig.get(ClashConfig.RESULTS_SIZE));
        for (int i = 0; i < shown; i++) {
            broadcast(s, placeLine(contest, ranking.get(i), i + 1));
        }
        broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.results.summary",
                Style.text(String.valueOf(ranking.size()), Style.TEXT), Style.text(String.valueOf(contest.totalCatches), Style.TEXT)).withColor(Style.MUTED)));

        // The contest's own record: the best winning score it has ever had.
        Entry winner = ranking.get(0);
        if (ClashConfig.get(ClashConfig.RECORDS)) {
            Records.Mark old = records.contests.get(def.id());
            if (old == null || winner.score > old.value) {
                records.contests.put(def.id(), mark(winner, def, winner.score, winner.best, now));
                if (old != null && ClashConfig.get(ClashConfig.ANNOUNCE_RECORDS)) {
                    broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.results.contest_record",
                            Style.text(winner.name, Style.ACCENT), def.metric().format(winner.score).copy().withColor(Style.TEXT),
                            def.metric().format(old.value).copy().withColor(Style.MUTED)).withColor(Style.RECORD)));
                }
            }
        }
        broadcast(s, Component.literal(" ").append(button("catchclash.button.records", "/catchclash records"))
                .append(Component.literal(" ")).append(button("catchclash.button.history", "/catchclash history")));
        broadcast(s, Component.literal(" "));

        // Each player who scored hears where they placed.
        for (int i = 0; i < ranking.size(); i++) {
            Entry entry = ranking.get(i);
            ServerPlayer player = s.getPlayerList().getPlayer(entry.player);
            if (player != null && i >= shown) {
                player.sendSystemMessage(Component.literal(" ").append(Lang.tr("catchclash.results.you", Style.place(i + 1),
                        Style.text(String.valueOf(ranking.size()), Style.TEXT), def.metric().format(entry.score).copy().withColor(Style.TEXT)).withColor(Style.MUTED)));
            }
        }

        if (ClashConfig.get(ClashConfig.TITLES)) {
            Component sub = Component.empty().append(Style.text(winner.name, Style.GOLD)).append(Style.text(" · ", Style.MUTED))
                    .append(def.metric().format(winner.score).copy().withColor(Style.TEXT));
            for (ServerPlayer player : s.getPlayerList().getPlayers()) {
                boolean won = player.getUUID().equals(winner.player);
                title(s, player, (won ? Lang.tr("catchclash.title.you_won") : Lang.tr("catchclash.title.winner", Style.text(winner.name, Style.GOLD)))
                        .withStyle(ChatFormatting.BOLD).withColor(Style.GOLD), won ? Component.literal(def.name()).withColor(Style.TEXT) : sub);
            }
        }
        sound(s, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f);

        // Stats, history and rewards.
        for (int i = 0; i < ranking.size(); i++) {
            Entry entry = ranking.get(i);
            Records.PlayerStats stats = records.player(entry.player, entry.name);
            stats.played++;
            stats.catches += entry.catches;
            if (i == 0) {
                stats.wins++;
            }
            if (i < 3) {
                stats.podiums++;
            }
        }
        Records.Result result = new Records.Result();
        result.contestId = def.id();
        result.contest = def.name();
        result.metric = def.metric().id();
        result.date = now;
        result.players = ranking.size();
        result.catches = contest.totalCatches;
        for (int i = 0; i < Math.min(3, ranking.size()); i++) {
            result.top.add(mark(ranking.get(i), def, ranking.get(i).score, ranking.get(i).best, now));
        }
        records.history.add(0, result);
        int keep = ClashConfig.get(ClashConfig.HISTORY_SIZE);
        while (records.history.size() > keep) {
            records.history.remove(records.history.size() - 1);
        }

        if (ranking.size() < def.minPlayers()) {
            broadcast(s, Component.literal(" ").append(Lang.tr("catchclash.results.too_few", def.minPlayers()).withColor(Style.MUTED)));
        } else {
            reward(s, contest, ranking);
        }
        CatchClash.LOGGER.info("{} ended: {} players, {} catches, won by {} ({})", def.id(), ranking.size(), contest.totalCatches,
                winner.name, def.metric().format(winner.score).getString());
    }

    private static Records.Mark mark(Entry entry, ContestDef def, double value, @Nullable CaughtMon mon, long now) {
        Records.Mark mark = new Records.Mark();
        mark.value = value;
        mark.player = entry.name;
        mark.uuid = entry.player;
        mark.date = now;
        mark.contest = def.name();
        mark.contestId = def.id();
        mark.mon = mon;
        return mark;
    }

    /** "1st  Alex  Gyarados  7.12 m", with a hover card on the Pokémon or the score. */
    public static MutableComponent placeLine(Contest contest, Entry entry, int place) {
        Metric metric = contest.def.metric();
        MutableComponent line = Component.literal("  ").append(Style.place(place)).append(Component.literal("  "))
                .append(Style.text(entry.name, Style.TEXT)).append(Component.literal("  "));
        Component score = metric.format(entry.score).copy().withColor(Style.placeColour(place));
        if (metric.kind == Metric.Kind.BEST && entry.best != null) {
            line.append(Cards.name(entry.best, entry.name, System.currentTimeMillis() - contest.elapsedMillis + entry.bestAt))
                    .append(Style.text(" · ", Style.MUTED)).append(score);
        } else {
            line.append(Cards.hover(score.copy().withStyle(ChatFormatting.UNDERLINE),
                    Cards.tally(metric, entry.catches, entry.species, entry.best)));
            if (metric == Metric.SHINY && entry.best != null) {
                line.append(Style.text(" · ", Style.MUTED)).append(Cards.name(entry.best, entry.name,
                        System.currentTimeMillis() - contest.elapsedMillis + entry.bestAt));
            }
        }
        return line;
    }

    // Rewards

    @Nullable
    private static Component rewardSummary(ContestDef def) {
        List<Component> parts = new ArrayList<>();
        for (ContestDef.Reward reward : def.rewards()) {
            if (reward.commands().isEmpty() || reward.to() < reward.from()) {
                continue;
            }
            if (reward.to() == Integer.MAX_VALUE) {
                parts.add(reward.from() == 1 ? Lang.tr("catchclash.rewards.everyone") : Lang.tr("catchclash.rewards.from", Style.place(reward.from())));
            } else if (reward.from() == reward.to()) {
                parts.add(Style.place(reward.from()));
            } else {
                parts.add(Component.empty().append(Style.place(reward.from())).append(Style.text("–", Style.MUTED)).append(Style.place(reward.to())));
            }
        }
        return parts.isEmpty() ? null : Filter.join(parts, Style.text(", ", Style.MUTED));
    }

    private static void reward(MinecraftServer s, Contest contest, List<Entry> ranking) {
        boolean queue = ClashConfig.get(ClashConfig.QUEUE_OFFLINE_REWARDS);
        for (int i = 0; i < ranking.size(); i++) {
            Entry entry = ranking.get(i);
            int place = i + 1;
            List<String> commands = new ArrayList<>();
            for (ContestDef.Reward reward : contest.def.rewards()) {
                if (reward.covers(place)) {
                    for (String command : reward.commands()) {
                        commands.add(fill(command, entry, place, contest.def));
                    }
                }
            }
            if (commands.isEmpty()) {
                continue;
            }
            ServerPlayer player = s.getPlayerList().getPlayer(entry.player);
            if (player != null) {
                run(s, commands);
            } else if (queue) {
                state.pendingRewards.computeIfAbsent(entry.player, u -> new ArrayList<>()).addAll(commands);
                state.pendingFrom.put(entry.player, contest.def.name());
                CatchClash.LOGGER.info("{} is offline; their {} reward commands will run when they join", entry.name, commands.size());
            }
        }
    }

    public static String fill(String command, Entry entry, int place, ContestDef def) {
        String out = command
                .replace("{player}", entry.name)
                .replace("{uuid}", entry.player.toString())
                .replace("{rank}", String.valueOf(place))
                .replace("{place}", String.valueOf(place))
                .replace("{score}", def.metric().format(entry.score).getString())
                .replace("{contest}", def.id())
                .replace("{contest_name}", def.name());
        Platform platform = Platforms.get();
        if (platform != null) {
            out = out.replace("{mod}", platform.name().toLowerCase(Locale.ROOT));
            int at;
            while ((at = out.indexOf("{ball:")) >= 0) {
                int close = out.indexOf('}', at);
                if (close < 0) {
                    break;
                }
                out = out.substring(0, at) + platform.ballItem(out.substring(at + 6, close).trim().toLowerCase(Locale.ROOT)) + out.substring(close + 1);
            }
        }
        return out.startsWith("/") ? out.substring(1) : out;
    }

    private static void run(MinecraftServer s, List<String> commands) {
        for (String command : commands) {
            try {
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), command);
            } catch (RuntimeException e) {
                CatchClash.LOGGER.error("Reward command failed: {}", command, e);
            }
        }
    }

    // Players

    public static void onJoin(ServerPlayer player) {
        MinecraftServer s = server;
        if (s == null) {
            return;
        }
        List<String> pending = state.pendingRewards.remove(player.getUUID());
        String from = state.pendingFrom.remove(player.getUUID());
        if (pending != null && !pending.isEmpty()) {
            player.sendSystemMessage(prefix().append(Lang.tr("catchclash.rewards.delivered", Style.text(from != null ? from : "?", Style.ACCENT)).withColor(Style.TEXT)));
            run(s, pending);
            dirty = true;
        }
        Contest contest = active;
        if (contest != null) {
            player.sendSystemMessage(prefix().append(Lang.tr("catchclash.join", name(contest.def),
                    Style.text(Style.duration(contest.remaining()), Style.TEXT)).withColor(Style.TEXT))
                    .append(Component.literal(" ")).append(button("catchclash.button.status", "/catchclash")));
        }
    }

    public static void onLeave(ServerPlayer player) {
        Hud.forget(player);
    }

    // Catches

    /** A player caught a wild Pokémon. Called by the platform on the server thread. */
    public static void onCapture(ServerPlayer player, CaughtMon mon) {
        Contest contest = active;
        MinecraftServer s = server;
        if (contest == null || s == null) {
            return;
        }
        Component rejected = reject(player, mon, contest);
        if (CatchClash.DEBUG) {
            CatchClash.LOGGER.info("Capture by {}: {} -> {}", player.getGameProfile().getName(), mon,
                    rejected == null ? "counted" : rejected.getString());
        }
        if (rejected != null) {
            actionBar(player, Component.empty().append(Style.text("✘ ", Style.BAD)).append(rejected.copy().withColor(Style.MUTED)));
            return;
        }
        UUID uuid = player.getUUID();
        String playerName = player.getGameProfile().getName();
        Entry entry = contest.entries.computeIfAbsent(uuid, u -> new Entry(u, playerName));
        entry.name = playerName;
        contest.counted.add(mon.uuid());
        records.markCounted(mon.uuid());
        contest.totalCatches++;
        boolean improved = entry.add(contest.def.metric(), mon, contest.elapsedMillis);
        dirty = true;

        speciesRecords(s, player, mon, contest);

        List<Entry> ranking = contest.ranking();
        int place = contest.placeOf(uuid);
        Metric metric = contest.def.metric();
        if (ClashConfig.get(ClashConfig.ACTION_BAR)) {
            MutableComponent bar = Component.empty().append(Style.text("✔ ", Style.GOOD));
            if (metric.kind == Metric.Kind.BEST) {
                bar.append(Lang.tr(improved ? "catchclash.counted.best" : "catchclash.counted.not_best",
                        Cards.species(mon.species()).copy().withColor(Style.TEXT),
                        metric.format(metric.value(mon)).copy().withColor(Style.TEXT),
                        metric.format(entry.score).copy().withColor(Style.TEXT)).withColor(Style.MUTED));
            } else if (improved) {
                bar.append(Lang.tr("catchclash.counted.count", Cards.species(mon.species()).copy().withColor(Style.TEXT),
                        metric.format(entry.score).copy().withColor(Style.TEXT)).withColor(Style.MUTED));
            } else {
                bar.append(Lang.tr("catchclash.counted.no_change", Cards.species(mon.species()).copy().withColor(Style.TEXT),
                        metric.format(entry.score).copy().withColor(Style.TEXT)).withColor(Style.MUTED));
            }
            if (place > 0) {
                bar.append(Style.text("  ·  ", Style.MUTED)).append(Lang.tr("catchclash.counted.place", Style.place(place),
                        Style.text(String.valueOf(ranking.size()), Style.TEXT)).withColor(Style.MUTED));
            }
            actionBar(player, bar);
        }

        if (!ranking.isEmpty() && !ranking.get(0).player.equals(contest.leader)) {
            Entry top = ranking.get(0);
            contest.leader = top.player;
            if (ClashConfig.get(ClashConfig.ANNOUNCE_LEAD_CHANGES)) {
                MutableComponent msg = prefix().append(Lang.tr("catchclash.lead", Style.text(top.name, Style.GOLD)).withColor(Style.TEXT))
                        .append(Component.literal(" "));
                if (metric.kind == Metric.Kind.BEST && top.best != null) {
                    msg.append(Cards.name(top.best, top.name, System.currentTimeMillis())).append(Style.text(" · ", Style.MUTED));
                }
                msg.append(metric.format(top.score).copy().withColor(Style.GOLD));
                broadcast(s, msg);
            }
            ServerPlayer leader = s.getPlayerList().getPlayer(top.player);
            if (leader != null && ClashConfig.get(ClashConfig.SOUNDS)) {
                leader.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.6f, 1.4f);
            }
        } else if (improved && ClashConfig.get(ClashConfig.SOUNDS)) {
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.6f, 1.2f);
        }

        if (contest.def.endOnFirst() && entry.score > 0) {
            end(true);
            return;
        }
        Hud.update(s, contest);
    }

    @Nullable
    private static Component reject(ServerPlayer player, CaughtMon mon, Contest contest) {
        if (!Perms.check(player, Perms.PLAY)) {
            return Lang.tr("catchclash.reject.no_permission");
        }
        if (player.gameMode.getGameModeForPlayer() == GameType.CREATIVE && !ClashConfig.get(ClashConfig.COUNT_CREATIVE)) {
            return Lang.tr("catchclash.reject.creative");
        }
        String dimension = player.level().dimension().location().toString();
        if (ClashConfig.get(ClashConfig.DIMENSION_BLACKLIST).contains(dimension)) {
            return Lang.tr("catchclash.reject.dimension");
        }
        if (ClashConfig.get(ClashConfig.SPECIES_BLACKLIST).stream().map(Filter::normalise).anyMatch(mon.species()::equals)) {
            return Lang.tr("catchclash.reject.blacklisted", Cards.species(mon.species()));
        }
        if (!ClashConfig.get(ClashConfig.COUNT_LEGENDARIES) && (mon.legendary() || mon.mythical() || mon.ultraBeast())) {
            return Lang.tr("catchclash.reject.special_excluded");
        }
        if (contest.counted.contains(mon.uuid()) || records.counted.contains(mon.uuid())) {
            return Lang.tr("catchclash.reject.counted_before");
        }
        if (mon.trainer() != null && !mon.trainer().equals(player.getUUID())) {
            return Lang.tr("catchclash.reject.owned_before");
        }
        return contest.def.filter().reject(mon);
    }

    private static void speciesRecords(MinecraftServer s, ServerPlayer player, CaughtMon mon, Contest contest) {
        if (!ClashConfig.get(ClashConfig.RECORDS)) {
            return;
        }
        Map<String, Records.Mark> marks = records.species.computeIfAbsent(mon.species(), k -> new java.util.TreeMap<>());
        long now = System.currentTimeMillis();
        for (Metric metric : List.of(Metric.SIZE, Metric.IV_TOTAL, Metric.LEVEL)) {
            double value = metric.value(mon);
            Records.Mark old = marks.get(metric.id());
            if (old != null && value <= old.value) {
                continue;
            }
            Records.Mark mark = new Records.Mark();
            mark.value = value;
            mark.player = player.getGameProfile().getName();
            mark.uuid = player.getUUID();
            mark.date = now;
            mark.contest = contest.def.name();
            mark.contestId = contest.def.id();
            mark.mon = mon;
            marks.put(metric.id(), mark);
            // Only beating an earlier record is news; the first of a species always sets one.
            if (old != null && metric == contest.def.metric() && ClashConfig.get(ClashConfig.ANNOUNCE_RECORDS)) {
                broadcast(s, prefix().append(Lang.tr("catchclash.record.species", Style.text(mark.player, Style.ACCENT),
                        Cards.name(mon, mark.player, now), metric.format(value).copy().withColor(Style.TEXT),
                        metric.format(old.value).copy().withColor(Style.MUTED)).withColor(Style.RECORD)));
                if (ClashConfig.get(ClashConfig.SOUNDS)) {
                    player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 0.8f, 0.8f);
                }
            }
        }
    }

    // Schedule

    /** Works out when the next scheduled contest is. {@code startup}: the server has just started. */
    private static void plan(boolean startup) {
        ClashConfig.ScheduleMode mode = ClashConfig.get(ClashConfig.SCHEDULE_MODE);
        long now = System.currentTimeMillis();
        warned = false;
        nextDef = null;
        switch (mode) {
            case OFF -> nextAt = -1;
            case INTERVAL -> {
                if (startup || nextAt < 0) {
                    nextAt = now + ClashConfig.get(ClashConfig.FIRST_DELAY_MINUTES) * 60_000L;
                } else if (active == null) {
                    nextAt = now + ClashConfig.get(ClashConfig.INTERVAL_MINUTES) * 60_000L;
                }
            }
            case TIMES -> nextAt = nextTime(now);
        }
    }

    private static long nextTime(long now) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDateTime current = LocalDateTime.now(zone).withSecond(0).withNano(0);
        long best = -1;
        for (String text : ClashConfig.get(ClashConfig.TIMES)) {
            LocalTime time;
            try {
                time = LocalTime.parse(text.trim());
            } catch (RuntimeException e) {
                continue;
            }
            LocalDateTime at = current.toLocalDate().atTime(time);
            if (!at.atZone(zone).toInstant().isAfter(java.time.Instant.ofEpochMilli(now))) {
                at = at.plusDays(1);
            }
            long millis = at.atZone(zone).toInstant().toEpochMilli();
            if (best < 0 || millis < best) {
                best = millis;
            }
        }
        return best;
    }

    private static void schedule(MinecraftServer s, long now) {
        if (nextAt < 0) {
            return;
        }
        if (active != null) {
            // INTERVAL counts from the end of a contest; TIMES just skips a slot that falls during one.
            if (ClashConfig.get(ClashConfig.SCHEDULE_MODE) == ClashConfig.ScheduleMode.TIMES && now >= nextAt) {
                nextAt = nextTime(now + 60_000);
            }
            return;
        }
        int online = s.getPlayerList().getPlayerCount();
        int min = ClashConfig.get(ClashConfig.MIN_PLAYERS);
        long warning = ClashConfig.get(ClashConfig.WARNING_MINUTES) * 60_000L;
        if (!warned && warning > 0 && now >= nextAt - warning && now < nextAt) {
            warned = true;
            if (online >= min) {
                nextDef = pick();
                if (nextDef != null) {
                    broadcast(s, prefix().append(Lang.tr("catchclash.soon", name(nextDef),
                            Style.text(Style.duration(nextAt - now + 999), Style.TEXT)).withColor(Style.TEXT)));
                    sound(s, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.8f, 1.2f);
                }
            }
        }
        if (now < nextAt) {
            return;
        }
        ContestDef def = nextDef != null ? nextDef : pick();
        if (online < min) {
            CatchClash.LOGGER.info("Skipping a scheduled contest: {} of the {} players needed are online", online, min);
        } else if (def == null) {
            CatchClash.LOGGER.warn("No contest can be scheduled: check schedule.contests and the files' \"scheduled\" flags");
        } else {
            state.lastScheduled = def.id();
            start(def, def.durationMillis(), "the schedule");
        }
        nextAt = -1;
        if (ClashConfig.get(ClashConfig.SCHEDULE_MODE) == ClashConfig.ScheduleMode.TIMES) {
            nextAt = nextTime(now + 60_000);
        } else if (active == null) {
            plan(false);
        }
        // With INTERVAL and a contest now running, plan() runs again when it ends.
    }

    @Nullable
    private static ContestDef pick() {
        List<ContestDef> pool = new ArrayList<>();
        List<? extends String> chosen = ClashConfig.get(ClashConfig.SCHEDULED_CONTESTS);
        if (chosen.isEmpty()) {
            Contests.all().stream().filter(ContestDef::scheduled).forEach(pool::add);
        } else {
            for (String id : chosen) {
                ContestDef def = Contests.get(id);
                if (def != null) {
                    pool.add(def);
                }
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        if (ClashConfig.get(ClashConfig.ORDER) == ClashConfig.Order.ROTATE) {
            ContestDef def = pool.get(Math.floorMod(state.rotate, pool.size()));
            state.rotate++;
            return def;
        }
        if (pool.size() > 1) {
            pool.removeIf(d -> d.id().equals(state.lastScheduled));
        }
        return pool.get(RANDOM.nextInt(pool.size()));
    }

    // Messages

    public static MutableComponent prefix() {
        return Component.empty().append(Style.text("⚔ ", Style.ACCENT_DARK)).append(Lang.tr("catchclash.prefix").withColor(Style.ACCENT))
                .append(Style.text(" » ", Style.MUTED));
    }

    public static MutableComponent name(ContestDef def) {
        MutableComponent name = Component.literal(def.name()).withColor(Style.ACCENT);
        if (!def.description().isEmpty()) {
            name = name.withStyle(st -> st.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(def.description()))));
        }
        return name;
    }

    public static MutableComponent button(String key, String command) {
        return Component.literal("[").append(Lang.tr(key)).append("]").withColor(Style.ACCENT)
                .withStyle(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    private static void broadcast(MinecraftServer s, Component message) {
        s.getPlayerList().broadcastSystemMessage(message, false);
    }

    private static void actionBar(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }

    private static void title(MinecraftServer s, @Nullable ServerPlayer only, Component title, Component subtitle) {
        for (ServerPlayer player : only != null ? List.of(only) : s.getPlayerList().getPlayers()) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 15));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
        }
    }

    private static void sound(MinecraftServer s, SoundEvent sound, float volume, float pitch) {
        if (!ClashConfig.get(ClashConfig.SOUNDS)) {
            return;
        }
        for (ServerPlayer player : s.getPlayerList().getPlayers()) {
            player.playNotifySound(sound, SoundSource.MASTER, volume, pitch);
        }
    }

    /** For /catchclash debug: adds a made-up catch for a made-up player, to fill the board for tests and screenshots. */
    public static void debugCatch(String playerName, CaughtMon mon) {
        Contest contest = active;
        MinecraftServer s = server;
        if (contest == null || s == null) {
            return;
        }
        UUID uuid = UUID.nameUUIDFromBytes(("catchclash-demo:" + playerName).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Entry entry = contest.entries.computeIfAbsent(uuid, u -> new Entry(u, playerName));
        contest.totalCatches++;
        entry.add(contest.def.metric(), mon, contest.elapsedMillis);
        List<Entry> ranking = contest.ranking();
        if (!ranking.isEmpty() && !ranking.get(0).player.equals(contest.leader)) {
            contest.leader = ranking.get(0).player;
        }
        Hud.update(s, contest);
    }

    /** For /catchclash extend. */
    public static void extend(long millis) {
        Contest contest = active;
        if (contest != null && server != null) {
            contest.durationMillis = Math.max(contest.elapsedMillis + 5_000, contest.durationMillis + millis);
            if (contest.remaining() > 60_000) {
                contest.finalMinuteDone = false;
            }
            dirty = true;
            Hud.update(server, contest);
            broadcast(server, prefix().append(Lang.tr("catchclash.extended",
                    Style.text(Style.clock(contest.remaining()), Style.TEXT)).withColor(Style.TEXT)));
        }
    }
}
