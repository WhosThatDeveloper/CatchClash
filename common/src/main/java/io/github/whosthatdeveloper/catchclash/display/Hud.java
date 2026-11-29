package io.github.whosthatdeveloper.catchclash.display;

import io.github.whosthatdeveloper.catchclash.config.ClashConfig;
import io.github.whosthatdeveloper.catchclash.contest.Contest;
import io.github.whosthatdeveloper.catchclash.contest.Entry;
import io.github.whosthatdeveloper.catchclash.contest.Style;
import io.github.whosthatdeveloper.catchclash.core.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.FixedFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The live display: a boss bar for everyone, and a sidebar leaderboard sent to each player on its own, so it can show
 * their own place and never touches the world's scoreboard. Both are vanilla, so players need nothing installed.
 */
public final class Hud {

    private static final String OBJECTIVE = "catchclash_live";
    private static final int MAX_LINES = 15;

    @Nullable
    private static ServerBossEvent bar;
    /** What each player's sidebar shows now, so only changed lines are sent. */
    private static final Map<UUID, List<Line>> sidebars = new HashMap<>();
    /** Players who turned the sidebar off with /catchclash hide. Saved with the rest of the state. */
    public static final Set<UUID> hidden = new HashSet<>();

    private record Line(Component left, Component right) {
    }

    private Hud() {
    }

    private static Objective objective(Component title) {
        return new Objective(new Scoreboard(), OBJECTIVE, ObjectiveCriteria.DUMMY, title, ObjectiveCriteria.RenderType.INTEGER,
                false, BlankFormat.INSTANCE);
    }

    /** Called once a second, and right away when something changes. */
    public static void update(MinecraftServer server, Contest contest) {
        List<Entry> ranking = contest.ranking();
        updateBar(server, contest, ranking);
        boolean sidebar = ClashConfig.get(ClashConfig.SIDEBAR);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (sidebar && !hidden.contains(player.getUUID())) {
                sendSidebar(player, contest, ranking);
            } else if (sidebars.containsKey(player.getUUID())) {
                removeSidebar(server, player);
            }
        }
    }

    private static void updateBar(MinecraftServer server, Contest contest, List<Entry> ranking) {
        if (!ClashConfig.get(ClashConfig.BOSSBAR)) {
            if (bar != null) {
                bar.removeAllPlayers();
                bar = null;
            }
            return;
        }
        if (bar == null) {
            bar = new ServerBossEvent(Component.empty(), contest.def.colour(), BossEvent.BossBarOverlay.NOTCHED_10);
        }
        long remaining = contest.remaining();
        MutableComponent title = Component.empty()
                .append(Component.literal(contest.def.name()).withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT))
                .append(Style.text("  ·  ", Style.MUTED))
                .append(Style.text("⏱ " + Style.clock(remaining), remaining <= 60_000 ? Style.BAD : Style.TEXT));
        if (!ranking.isEmpty()) {
            Entry top = ranking.get(0);
            title.append(Style.text("  ·  ", Style.MUTED))
                    .append(Lang.tr("catchclash.bar.leader", Style.text(top.name, Style.GOLD), contest.def.metric().format(top.score).copy().withColor(Style.TEXT))
                            .withColor(Style.MUTED));
        } else {
            title.append(Style.text("  ·  ", Style.MUTED)).append(Lang.tr("catchclash.bar.no_leader").withColor(Style.MUTED));
        }
        bar.setName(title);
        bar.setColor(contest.def.colour());
        bar.setProgress(contest.durationMillis <= 0 ? 0 : Math.max(0f, Math.min(1f, remaining / (float) contest.durationMillis)));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!bar.getPlayers().contains(player)) {
                bar.addPlayer(player);
            }
        }
    }

    private static void sendSidebar(ServerPlayer player, Contest contest, List<Entry> ranking) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(contest.def.metric().label().copy().withColor(Style.MUTED), Component.empty()));
        Component filter = contest.def.filterText();
        if (filter != null) {
            lines.add(new Line(filter.copy().withColor(Style.MUTED), Component.empty()));
        }
        lines.add(new Line(Component.literal(" "), Component.empty()));
        int size = ClashConfig.get(ClashConfig.SIDEBAR_SIZE);
        int place = 0;
        boolean shownSelf = false;
        for (Entry entry : ranking) {
            place++;
            if (place > size) {
                break;
            }
            boolean self = entry.player.equals(player.getUUID());
            shownSelf |= self;
            lines.add(new Line(Component.empty()
                    .append(Style.text(place + ". ", Style.placeColour(place)).withStyle(ChatFormatting.BOLD))
                    .append(Style.text(entry.name, self ? Style.ACCENT : Style.TEXT)),
                    contest.def.metric().format(entry.score).copy().withColor(self ? Style.ACCENT : Style.placeColour(place))));
        }
        if (ranking.isEmpty()) {
            lines.add(new Line(Lang.tr("catchclash.sidebar.empty").withColor(Style.MUTED), Component.empty()));
        }
        if (!shownSelf) {
            int mine = contest.placeOf(player.getUUID());
            lines.add(new Line(Style.text("···", Style.MUTED), Component.empty()));
            if (mine > 0) {
                Entry entry = contest.entries.get(player.getUUID());
                lines.add(new Line(Component.empty().append(Style.text(mine + ". ", Style.ACCENT).withStyle(ChatFormatting.BOLD))
                        .append(Lang.tr("catchclash.sidebar.you").withColor(Style.ACCENT)),
                        contest.def.metric().format(entry.score).copy().withColor(Style.ACCENT)));
            } else {
                lines.add(new Line(Lang.tr("catchclash.sidebar.join").withColor(Style.ACCENT), Component.empty()));
            }
        }
        lines.add(new Line(Component.literal("  "), Component.empty()));
        long remaining = contest.remaining();
        lines.add(new Line(Lang.tr("catchclash.sidebar.time").withColor(Style.MUTED),
                Style.text(Style.clock(remaining), remaining <= 60_000 ? Style.BAD : Style.TEXT)));
        lines.add(new Line(Lang.tr("catchclash.sidebar.trainers").withColor(Style.MUTED), Style.text(String.valueOf(ranking.size()), Style.TEXT)));
        if (lines.size() > MAX_LINES) {
            lines = lines.subList(0, MAX_LINES);
        }

        List<Line> before = sidebars.get(player.getUUID());
        if (before == null) {
            Objective objective = objective(title(contest));
            player.connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD));
            player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective));
            before = List.of();
        }
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (i < before.size() && Objects.equals(before.get(i), line)) {
                continue;
            }
            NumberFormat right = line.right().getString().isEmpty() ? BlankFormat.INSTANCE : new FixedFormat(line.right());
            // Higher scores sit higher, so line 0 gets the top score.
            player.connection.send(new ClientboundSetScorePacket("cc" + i, OBJECTIVE, MAX_LINES - i, Optional.of(line.left()), Optional.of(right)));
        }
        for (int i = lines.size(); i < before.size(); i++) {
            player.connection.send(new ClientboundResetScorePacket("cc" + i, OBJECTIVE));
        }
        sidebars.put(player.getUUID(), List.copyOf(lines));
    }

    private static Component title(Contest contest) {
        return Component.empty()
                .append(Style.text("⚔ ", Style.ACCENT_DARK))
                .append(Component.literal(contest.def.name()).withStyle(ChatFormatting.BOLD).withColor(Style.ACCENT))
                .append(Style.text(" ⚔", Style.ACCENT_DARK));
    }

    /** Takes the sidebar away from one player and gives them back whatever the server's scoreboard shows there. */
    public static void removeSidebar(MinecraftServer server, ServerPlayer player) {
        if (sidebars.remove(player.getUUID()) == null) {
            return;
        }
        player.connection.send(new ClientboundSetObjectivePacket(objective(Component.empty()), ClientboundSetObjectivePacket.METHOD_REMOVE));
        Objective own = server.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
        if (own != null) {
            player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, own));
        }
    }

    /** Ends the display for everyone. */
    public static void clear(MinecraftServer server) {
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            removeSidebar(server, player);
        }
        sidebars.clear();
    }

    /** A player left: forget what their sidebar showed, so it is sent whole if they come back. */
    public static void forget(ServerPlayer player) {
        sidebars.remove(player.getUUID());
        if (bar != null) {
            bar.removePlayer(player);
        }
    }
}
