package io.github.whosthatdeveloper.catchclash.platform;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Permission checks. Each loader plugs in its permission system (NeoForge's PermissionAPI, or the Fabric Permissions
 * API that LuckPerms and friends implement); with none, the vanilla operator level decides.
 */
public final class Perms {

    /** Whether a player's catches count in contests. Everyone by default; take it away to keep staff out. */
    public static final String PLAY = "catchclash.play";
    /** /catchclash, top, list, records, history, next, hide and show. */
    public static final String VIEW = "catchclash.command.view";
    /** /catchclash start, end, cancel and extend. */
    public static final String RUN = "catchclash.command.run";
    /** /catchclash reload and records reset. */
    public static final String ADMIN = "catchclash.command.admin";

    public static final List<String> ALL = List.of(PLAY, VIEW, RUN, ADMIN);

    /** The operator level each node falls back to: 0 for everyone, 2 for operators. */
    public static int defaultLevel(String node) {
        return node.equals(RUN) || node.equals(ADMIN) ? 2 : 0;
    }

    public interface Checker {
        boolean check(ServerPlayer player, String node, int defaultLevel);
    }

    private static Checker checker = (player, node, level) -> player.hasPermissions(level);

    private Perms() {
    }

    public static void set(Checker newChecker) {
        checker = newChecker;
    }

    public static boolean check(ServerPlayer player, String node) {
        return checker.check(player, node, defaultLevel(node));
    }

    /** For commands: the console and command blocks go by their own operator level. */
    public static boolean check(CommandSourceStack source, String node) {
        ServerPlayer player = source.getPlayer();
        return player != null ? check(player, node) : source.hasPermission(defaultLevel(node));
    }
}
