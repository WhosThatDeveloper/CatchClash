package io.github.whosthatdeveloper.catchclash.neoforge;

import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.command.ClashCommand;
import io.github.whosthatdeveloper.catchclash.config.ClashConfig;
import io.github.whosthatdeveloper.catchclash.contest.ContestManager;
import io.github.whosthatdeveloper.catchclash.platform.Perms;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.HashMap;
import java.util.Map;

/** The NeoForge side: works with Pixelmon or Cobblemon, and prefers Pixelmon if both are installed. */
@Mod(CatchClash.MOD_ID)
public class CatchClashNeoForge {

    private static final Map<String, PermissionNode<Boolean>> NODES = new HashMap<>();

    static {
        for (String node : Perms.ALL) {
            int level = Perms.defaultLevel(node);
            NODES.put(node, new PermissionNode<>(CatchClash.MOD_ID, node.substring(CatchClash.MOD_ID.length() + 1), PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> player != null && player.hasPermissions(level)));
        }
    }

    public CatchClashNeoForge(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, ClashConfig.SPEC);
        ContestManager.init(FMLPaths.CONFIGDIR.get());
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(CatchClashNeoForge::detect));

        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, event -> ContestManager.serverStarted(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> ContestManager.serverStopping(event.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> ContestManager.tick(event.getServer()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                ContestManager.onJoin(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                ContestManager.onLeave(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> ClashCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(PermissionGatherEvent.Nodes.class, event -> event.addNodes(NODES.values().toArray(new PermissionNode<?>[0])));
        Perms.set((player, node, level) -> {
            PermissionNode<Boolean> permission = NODES.get(node);
            return permission != null ? PermissionAPI.getPermission(player, permission) : player.hasPermissions(level);
        });
    }

    /** The platform classes are loaded by name, only once their mod is known to be there. */
    private static void detect() {
        Platform platform = null;
        try {
            if (ModList.get().isLoaded("pixelmon")) {
                platform = create("io.github.whosthatdeveloper.catchclash.pixelmon.PixelmonPlatform");
            } else if (ModList.get().isLoaded("cobblemon")) {
                platform = create("io.github.whosthatdeveloper.catchclash.cobblemon.CobblemonPlatform");
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            CatchClash.LOGGER.error("Could not start the Pokémon platform; contests will have nothing to count", e);
        }
        Platforms.set(platform);
    }

    private static Platform create(String className) throws ReflectiveOperationException {
        return (Platform) Class.forName(className).getDeclaredConstructor().newInstance();
    }
}
