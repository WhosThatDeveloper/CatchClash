package io.github.whosthatdeveloper.catchclash.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.contest.Contest;
import io.github.whosthatdeveloper.catchclash.contest.ContestDef;
import io.github.whosthatdeveloper.catchclash.contest.ContestManager;
import io.github.whosthatdeveloper.catchclash.contest.Contests;
import io.github.whosthatdeveloper.catchclash.contest.Entry;
import io.github.whosthatdeveloper.catchclash.contest.Filter;
import io.github.whosthatdeveloper.catchclash.contest.Metric;
import io.github.whosthatdeveloper.catchclash.contest.Style;
import io.github.whosthatdeveloper.catchclash.core.Lang;
import io.github.whosthatdeveloper.catchclash.data.Records;
import io.github.whosthatdeveloper.catchclash.display.Cards;
import io.github.whosthatdeveloper.catchclash.display.Hud;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Perms;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** {@code /catchclash}: see the contest, the records and the history; operators start, end and reload. */
public final class ClashCommand {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ROOT);
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ROOT);

    private static final SuggestionProvider<CommandSourceStack> CONTESTS = (ctx, b) -> SharedSuggestionProvider.suggest(Contests.ids(), b);
    private static final SuggestionProvider<CommandSourceStack> SPECIES = (ctx, b) -> {
        Platform platform = Platforms.get();
        return SharedSuggestionProvider.suggest(platform != null ? platform.species() : List.of(), b);
    };
    private static final SuggestionProvider<CommandSourceStack> DURATIONS = (ctx, b) -> SharedSuggestionProvider.suggest(List.of("5m", "10m", "15m", "20m", "30m", "1h"), b);

    private ClashCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(CatchClash.MOD_ID)
                .requires(s -> Perms.check(s, Perms.VIEW))
                .executes(ClashCommand::status)
                .then(Commands.literal("top").executes(ClashCommand::top))
                .then(Commands.literal("list").executes(ClashCommand::list))
                .then(Commands.literal("info").then(Commands.argument("contest", StringArgumentType.word()).suggests(CONTESTS)
                        .executes(ctx -> info(ctx, StringArgumentType.getString(ctx, "contest")))))
                .then(Commands.literal("records").executes(ClashCommand::records)
                        .then(Commands.argument("species", StringArgumentType.word()).suggests(SPECIES)
                                .executes(ctx -> speciesRecords(ctx, StringArgumentType.getString(ctx, "species")))))
                .then(Commands.literal("history").executes(ClashCommand::history))
                .then(Commands.literal("next").executes(ClashCommand::next))
                .then(Commands.literal("hide").executes(ctx -> sidebar(ctx, true)))
                .then(Commands.literal("show").executes(ctx -> sidebar(ctx, false)))
                .then(Commands.literal("start").requires(s -> Perms.check(s, Perms.RUN))
                        .then(Commands.argument("contest", StringArgumentType.word()).suggests(CONTESTS)
                                .executes(ctx -> start(ctx, StringArgumentType.getString(ctx, "contest"), null))
                                .then(Commands.argument("duration", StringArgumentType.word()).suggests(DURATIONS)
                                        .executes(ctx -> start(ctx, StringArgumentType.getString(ctx, "contest"), StringArgumentType.getString(ctx, "duration"))))))
                .then(Commands.literal("end").requires(s -> Perms.check(s, Perms.RUN)).executes(ctx -> end(ctx, true)))
                .then(Commands.literal("cancel").requires(s -> Perms.check(s, Perms.RUN)).executes(ctx -> end(ctx, false)))
                .then(Commands.literal("extend").requires(s -> Perms.check(s, Perms.RUN))
                        .then(Commands.argument("duration", StringArgumentType.word()).suggests(DURATIONS)
                                .executes(ctx -> extend(ctx, StringArgumentType.getString(ctx, "duration")))))
                .then(Commands.literal("reload").requires(s -> Perms.check(s, Perms.ADMIN)).executes(ClashCommand::reload))
                .then(Commands.literal("resetrecords").requires(s -> Perms.check(s, Perms.ADMIN))
                        .then(Commands.literal("all").executes(ctx -> reset(ctx, null)))
                        .then(Commands.argument("species_or_contest", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        java.util.stream.Stream.concat(ContestManager.records().species.keySet().stream(),
                                                ContestManager.records().contests.keySet().stream()).distinct().toList(), b))
                                .executes(ctx -> reset(ctx, StringArgumentType.getString(ctx, "species_or_contest")))));
        if (CatchClash.DEBUG) {
            root.then(Commands.literal("debug").requires(s -> s.hasPermission(2))
                    .then(Commands.literal("catch")
                            .then(Commands.argument("player", StringArgumentType.word())
                                    .then(Commands.argument("species", StringArgumentType.word()).suggests(SPECIES)
                                            .then(Commands.argument("level", IntegerArgumentType.integer(1, 100))
                                                    .then(Commands.argument("height", DoubleArgumentType.doubleArg(0.01, 100))
                                                            .then(Commands.argument("ivs", IntegerArgumentType.integer(0, 186))
                                                                    .executes(ctx -> debugCatch(ctx, false))
                                                                    .then(Commands.argument("shiny", BoolArgumentType.bool())
                                                                            .executes(ctx -> debugCatch(ctx, BoolArgumentType.getBool(ctx, "shiny")))))))))));
        }
        dispatcher.register(root);
    }

    private static void send(CommandContext<CommandSourceStack> ctx, Component message) {
        ctx.getSource().sendSystemMessage(message);
    }

    private static MutableComponent header(Component title) {
        return Component.empty().append(Style.text("⚔ ", Style.ACCENT_DARK))
                .append(title.copy().withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT))
                .append(Style.text(" ⚔", Style.ACCENT_DARK));
    }

    // Players

    private static int status(CommandContext<CommandSourceStack> ctx) {
        Contest contest = ContestManager.active();
        if (contest == null) {
            send(ctx, ContestManager.prefix().append(Lang.tr("catchclash.status.none").withColor(Style.MUTED)));
            next(ctx);
            if (Perms.check(ctx.getSource(), Perms.RUN)) {
                send(ctx, Component.literal(" ").append(ContestManager.button("catchclash.button.list", "/catchclash list")));
            }
            return 0;
        }
        board(ctx, contest, 5);
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> ctx) {
        Contest contest = ContestManager.active();
        if (contest == null) {
            send(ctx, ContestManager.prefix().append(Lang.tr("catchclash.status.none").withColor(Style.MUTED)));
            return 0;
        }
        board(ctx, contest, 15);
        return 1;
    }

    private static void board(CommandContext<CommandSourceStack> ctx, Contest contest, int size) {
        ContestDef def = contest.def;
        send(ctx, header(Component.literal(def.name())).append(Style.text("  " + Style.clock(contest.remaining()), Style.TEXT))
                .append(Lang.tr("catchclash.status.left").withColor(Style.MUTED)));
        if (!def.description().isEmpty()) {
            send(ctx, Component.literal(" ").append(Style.text(def.description(), Style.TEXT)));
        }
        MutableComponent goal = Component.literal(" ").append(Lang.tr("catchclash.start.goal", def.metric().label().copy().withColor(Style.ACCENT)).withColor(Style.MUTED));
        Component filter = def.filterText();
        if (filter != null) {
            goal.append(Style.text(" · ", Style.MUTED)).append(filter.copy().withColor(Style.TEXT));
        }
        send(ctx, goal);
        List<Entry> ranking = contest.ranking();
        if (ranking.isEmpty()) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.sidebar.empty").withColor(Style.MUTED)));
        }
        for (int i = 0; i < Math.min(size, ranking.size()); i++) {
            send(ctx, ContestManager.placeLine(contest, ranking.get(i), i + 1));
        }
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player != null) {
            int place = contest.placeOf(player.getUUID());
            Entry mine = contest.entries.get(player.getUUID());
            if (place > size && mine != null) {
                send(ctx, ContestManager.placeLine(contest, mine, place));
            } else if (place == 0) {
                send(ctx, Component.literal(" ").append(Lang.tr("catchclash.status.not_scored").withColor(Style.MUTED)));
            }
        }
        send(ctx, Component.literal(" ").append(Lang.tr("catchclash.results.summary",
                Style.text(String.valueOf(ranking.size()), Style.TEXT), Style.text(String.valueOf(contest.totalCatches), Style.TEXT)).withColor(Style.MUTED)));
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        send(ctx, header(Lang.tr("catchclash.list.header")));
        boolean canStart = Perms.check(ctx.getSource(), Perms.RUN);
        for (ContestDef def : Contests.all()) {
            MutableComponent line = Component.literal(" ").append(ContestManager.name(def))
                    .append(Style.text(" · ", Style.MUTED)).append(def.metric().label().copy().withColor(Style.TEXT));
            Component filter = def.filterText();
            if (filter != null) {
                line.append(Style.text(" · ", Style.MUTED)).append(filter.copy().withColor(Style.TEXT));
            }
            line.append(Style.text(" · " + Style.duration(def.durationMillis()), Style.MUTED));
            line.append(Component.literal(" ")).append(ContestManager.button("catchclash.button.info", "/catchclash info " + def.id()));
            if (canStart) {
                line.append(Component.literal(" ")).append(ContestManager.button("catchclash.button.start", "/catchclash start " + def.id()));
            }
            send(ctx, line);
        }
        if (Contests.all().isEmpty()) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.list.empty").withColor(Style.MUTED)));
        }
        return Contests.all().size();
    }

    private static int info(CommandContext<CommandSourceStack> ctx, String id) {
        ContestDef def = Contests.get(id);
        if (def == null) {
            ctx.getSource().sendFailure(Lang.tr("catchclash.error.unknown_contest", id));
            return 0;
        }
        send(ctx, header(Component.literal(def.name())).append(Style.text("  (" + def.id() + ")", Style.MUTED)));
        if (!def.description().isEmpty()) {
            send(ctx, Component.literal(" ").append(Style.text(def.description(), Style.TEXT)));
        }
        MutableComponent goal = Component.literal(" ").append(Lang.tr("catchclash.start.goal", def.metric().label().copy().withColor(Style.ACCENT)).withColor(Style.MUTED));
        Component filter = def.filterText();
        if (filter != null) {
            goal.append(Style.text(" · ", Style.MUTED)).append(filter.copy().withColor(Style.TEXT));
        }
        goal.append(Style.text(" · " + Style.duration(def.durationMillis()), Style.MUTED));
        send(ctx, goal);
        Records.Mark best = ContestManager.records().contests.get(def.id());
        if (best != null) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.info.record", Style.text(best.player, Style.ACCENT),
                    def.metric().format(best.value).copy().withColor(Style.TEXT), Style.text(DAY.format(date(best.date)), Style.MUTED)).withColor(Style.MUTED)));
        }
        if (Perms.check(ctx.getSource(), Perms.RUN)) {
            for (ContestDef.Reward reward : def.rewards()) {
                String places = reward.to() == Integer.MAX_VALUE ? (reward.from() == 1 ? "all" : reward.from() + "+")
                        : reward.from() == reward.to() ? String.valueOf(reward.from()) : reward.from() + "-" + reward.to();
                for (String command : reward.commands()) {
                    send(ctx, Component.literal("  ").append(Style.text(places, Style.ACCENT)).append(Style.text("  /" + command, Style.MUTED)));
                }
            }
        }
        return 1;
    }

    private static int records(CommandContext<CommandSourceStack> ctx) {
        Records records = ContestManager.records();
        send(ctx, header(Lang.tr("catchclash.records.header")));
        boolean any = false;
        for (ContestDef def : Contests.all()) {
            Records.Mark mark = records.contests.get(def.id());
            if (mark == null) {
                continue;
            }
            any = true;
            MutableComponent line = Component.literal(" ").append(ContestManager.name(def)).append(Style.text("  ", Style.MUTED))
                    .append(Style.text(mark.player, Style.TEXT)).append(Style.text(" · ", Style.MUTED));
            if (def.metric().kind == Metric.Kind.BEST && mark.mon != null) {
                line.append(Cards.name(mark.mon, mark.player, mark.date)).append(Style.text(" · ", Style.MUTED));
            }
            line.append(def.metric().format(mark.value).copy().withColor(Style.GOLD))
                    .append(Style.text("  " + DAY.format(date(mark.date)), Style.MUTED));
            send(ctx, line);
        }
        if (!any) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.records.none").withColor(Style.MUTED)));
        }
        List<Map.Entry<UUID, Records.PlayerStats>> fame = records.hallOfFame(5);
        if (!fame.isEmpty()) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.records.fame").withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT)));
            for (int i = 0; i < fame.size(); i++) {
                Records.PlayerStats stats = fame.get(i).getValue();
                send(ctx, Component.literal("  ").append(Style.text((i + 1) + ". ", Style.placeColour(i + 1)).withStyle(ChatFormatting.BOLD))
                        .append(Style.text(stats.name, Style.TEXT)).append(Style.text("  ", Style.MUTED))
                        .append(Lang.tr("catchclash.records.fame_line", Style.text(String.valueOf(stats.wins), Style.GOLD),
                                Style.text(String.valueOf(stats.podiums), Style.TEXT), Style.text(String.valueOf(stats.catches), Style.TEXT)).withColor(Style.MUTED)));
            }
        }
        send(ctx, Component.literal(" ").append(Lang.tr("catchclash.records.species_hint",
                Style.text("/catchclash records <species>", Style.ACCENT)).withColor(Style.MUTED)));
        return 1;
    }

    private static int speciesRecords(CommandContext<CommandSourceStack> ctx, String species) {
        String id = Filter.normalise(species);
        Map<String, Records.Mark> marks = ContestManager.records().species.get(id);
        send(ctx, header(Lang.tr("catchclash.records.species_header", Cards.species(id))));
        if (marks == null || marks.isEmpty()) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.records.species_none", Cards.species(id)).withColor(Style.MUTED)));
            return 0;
        }
        for (Metric metric : List.of(Metric.SIZE, Metric.IV_TOTAL, Metric.LEVEL)) {
            Records.Mark mark = marks.get(metric.id());
            if (mark == null) {
                continue;
            }
            MutableComponent line = Component.literal(" ").append(Lang.tr("catchclash.records.kind." + metric.id()).withColor(Style.MUTED))
                    .append(Component.literal("  ")).append(metric.format(mark.value).copy().withColor(Style.GOLD))
                    .append(Style.text("  " + mark.player + " · ", Style.TEXT));
            if (mark.mon != null) {
                line.append(Cards.hover(Lang.tr("catchclash.records.details").withStyle(ChatFormatting.UNDERLINE).withColor(Style.ACCENT),
                        Cards.card(mark.mon, mark.player, mark.date)));
            }
            line.append(Style.text("  " + mark.contest + ", " + DAY.format(date(mark.date)), Style.MUTED));
            send(ctx, line);
        }
        return 1;
    }

    private static int history(CommandContext<CommandSourceStack> ctx) {
        List<Records.Result> history = ContestManager.records().history;
        send(ctx, header(Lang.tr("catchclash.history.header")));
        if (history.isEmpty()) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.history.none").withColor(Style.MUTED)));
            return 0;
        }
        for (Records.Result result : history.subList(0, Math.min(10, history.size()))) {
            Metric metric = Metric.byId(result.metric);
            MutableComponent line = Component.literal(" ").append(Style.text(DAY_TIME.format(date(result.date)) + "  ", Style.MUTED))
                    .append(Style.text(result.contest, Style.ACCENT));
            for (int i = 0; i < result.top.size(); i++) {
                Records.Mark mark = result.top.get(i);
                MutableComponent who = Component.literal(mark.player).withColor(Style.placeColour(i + 1));
                if (mark.mon != null) {
                    who = Cards.hover(who, Cards.card(mark.mon, mark.player, mark.date));
                }
                line.append(Style.text(i == 0 ? "  " : ", ", Style.MUTED)).append(who);
                if (metric != null) {
                    line.append(Style.text(" ", Style.MUTED)).append(metric.format(mark.value).copy().withColor(Style.MUTED));
                }
            }
            line.append(Style.text("  (" + result.players + ")", Style.MUTED));
            send(ctx, line);
        }
        return history.size();
    }

    private static int next(CommandContext<CommandSourceStack> ctx) {
        long at = ContestManager.nextAt();
        if (ContestManager.active() != null) {
            send(ctx, ContestManager.prefix().append(Lang.tr("catchclash.next.running", ContestManager.name(ContestManager.active().def)).withColor(Style.TEXT)));
        } else if (at < 0) {
            send(ctx, Component.literal(" ").append(Lang.tr("catchclash.next.none").withColor(Style.MUTED)));
        } else {
            long in = at - System.currentTimeMillis();
            ContestDef def = ContestManager.nextDef();
            Component when = Style.text(Style.duration(Math.max(60_000, in)), Style.TEXT);
            send(ctx, Component.literal(" ").append(def != null
                    ? Lang.tr("catchclash.next.named", ContestManager.name(def), when).withColor(Style.MUTED)
                    : Lang.tr("catchclash.next.in", when).withColor(Style.MUTED)));
        }
        return 1;
    }

    private static int sidebar(CommandContext<CommandSourceStack> ctx, boolean hide) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            return 0;
        }
        if (hide) {
            Hud.hidden.add(player.getUUID());
            Hud.removeSidebar(ctx.getSource().getServer(), player);
        } else {
            Hud.hidden.remove(player.getUUID());
            Contest contest = ContestManager.active();
            if (contest != null) {
                Hud.update(ctx.getSource().getServer(), contest);
            }
        }
        ContestManager.markDirty();
        send(ctx, ContestManager.prefix().append(Lang.tr(hide ? "catchclash.sidebar.hidden" : "catchclash.sidebar.shown").withColor(Style.TEXT)));
        return 1;
    }

    // Operators

    private static int start(CommandContext<CommandSourceStack> ctx, String id, String durationText) {
        ContestDef def = Contests.get(id);
        if (def == null) {
            ctx.getSource().sendFailure(Lang.tr("catchclash.error.unknown_contest", id));
            return 0;
        }
        long duration = def.durationMillis();
        if (durationText != null) {
            duration = Style.parseDuration(durationText);
            if (duration < 10_000 || duration > 7L * 24 * 3_600_000) {
                ctx.getSource().sendFailure(Lang.tr("catchclash.error.duration", durationText));
                return 0;
            }
        }
        Component error = ContestManager.start(def, duration, ctx.getSource().getTextName());
        if (error != null) {
            ctx.getSource().sendFailure(error);
            return 0;
        }
        return 1;
    }

    private static int end(CommandContext<CommandSourceStack> ctx, boolean award) {
        if (!ContestManager.end(award)) {
            ctx.getSource().sendFailure(Lang.tr("catchclash.status.none"));
            return 0;
        }
        return 1;
    }

    private static int extend(CommandContext<CommandSourceStack> ctx, String durationText) {
        Contest contest = ContestManager.active();
        long millis = Style.parseDuration(durationText.startsWith("-") ? durationText.substring(1) : durationText);
        if (contest == null) {
            ctx.getSource().sendFailure(Lang.tr("catchclash.status.none"));
            return 0;
        }
        if (millis <= 0) {
            ctx.getSource().sendFailure(Lang.tr("catchclash.error.duration", durationText));
            return 0;
        }
        ContestManager.extend(durationText.startsWith("-") ? -millis : millis);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        List<String> problems = ContestManager.reload();
        ctx.getSource().sendSuccess(() -> ContestManager.prefix().append(Lang.tr("catchclash.reloaded",
                Style.text(String.valueOf(Contests.all().size()), Style.TEXT)).withColor(Style.TEXT)), true);
        for (String problem : problems) {
            ctx.getSource().sendSystemMessage(Component.literal("  ⚠ " + problem).withColor(Style.BAD));
        }
        return Contests.all().size();
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, String what) {
        Records records = ContestManager.records();
        if (what == null) {
            records.species.clear();
            records.contests.clear();
            records.players.clear();
            records.history.clear();
        } else {
            String id = Filter.normalise(what);
            boolean removed = records.species.remove(id) != null;
            removed |= records.contests.remove(id) != null;
            if (!removed) {
                ctx.getSource().sendFailure(Lang.tr("catchclash.error.no_records", what));
                return 0;
            }
        }
        ContestManager.markDirty();
        ctx.getSource().sendSuccess(() -> ContestManager.prefix().append(Lang.tr("catchclash.records.reset",
                Style.text(what == null ? "all" : what, Style.TEXT)).withColor(Style.TEXT)), true);
        return 1;
    }

    private static int debugCatch(CommandContext<CommandSourceStack> ctx, boolean shiny) {
        Platform platform = Platforms.get();
        String species = Filter.normalise(StringArgumentType.getString(ctx, "species"));
        CaughtMon sample = platform != null ? platform.sample(species, IntegerArgumentType.getInteger(ctx, "level"), shiny) : null;
        if (sample == null) {
            ctx.getSource().sendFailure(Component.literal("Unknown species " + species));
            return 0;
        }
        CaughtMon mon = new CaughtMon(UUID.randomUUID(), sample.species(), sample.dex(), sample.form(), sample.types(), shiny,
                sample.level(), IntegerArgumentType.getInteger(ctx, "ivs"), sample.ivMax(), sample.nature(), sample.gender(), sample.ball(),
                DoubleArgumentType.getDouble(ctx, "height"), sample.sizeLabel(), sample.scale(), sample.legendary(), sample.mythical(),
                sample.ultraBeast(), null);
        ContestManager.debugCatch(StringArgumentType.getString(ctx, "player"), mon);
        return 1;
    }

    private static java.time.ZonedDateTime date(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
    }
}
