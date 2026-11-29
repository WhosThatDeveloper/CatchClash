package io.github.whosthatdeveloper.catchclash.fabric;

import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.NeoForgeConfigRegistry;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.cobblemon.CobblemonPlatform;
import io.github.whosthatdeveloper.catchclash.command.ClashCommand;
import io.github.whosthatdeveloper.catchclash.config.ClashConfig;
import io.github.whosthatdeveloper.catchclash.contest.ContestManager;
import io.github.whosthatdeveloper.catchclash.platform.Perms;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.neoforged.fml.config.ModConfig;

/** The Fabric side: Cobblemon only, as Pixelmon is a NeoForge mod. */
public class CatchClashFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        // The same config file, format and live reload as on NeoForge, through Forge Config API Port (bundled).
        NeoForgeConfigRegistry.INSTANCE.register(CatchClash.MOD_ID, ModConfig.Type.SERVER, ClashConfig.SPEC);
        ContestManager.init(FabricLoader.getInstance().getConfigDir());

        ServerLifecycleEvents.SERVER_STARTED.register(ContestManager::serverStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(ContestManager::serverStopping);
        ServerTickEvents.END_SERVER_TICK.register(ContestManager::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ContestManager.onJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ContestManager.onLeave(handler.getPlayer()));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> ClashCommand.register(dispatcher));
        // LuckPerms and other permission mods answer through the Fabric Permissions API (bundled); without one, the
        // operator level decides.
        Perms.set((player, node, level) -> Permissions.check(player, node, level));

        // fabric.mod.json requires Cobblemon, but check anyway so a missing one is a log line rather than a crash.
        Platforms.set(FabricLoader.getInstance().isModLoaded("cobblemon") ? new CobblemonPlatform() : null);
    }
}
