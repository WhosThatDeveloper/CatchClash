package io.github.whosthatdeveloper.catchclash.platform;

import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.contest.ContestManager;
import org.jetbrains.annotations.Nullable;

/**
 * The Pokémon mod in use. Each loader picks it at start-up from the mods that are installed, and only then loads that
 * platform's classes, so the other mod's classes are never touched.
 */
public final class Platforms {

    @Nullable
    private static Platform active;

    private Platforms() {
    }

    public static void set(@Nullable Platform platform) {
        active = platform;
        if (platform == null) {
            CatchClash.LOGGER.warn("Neither Pixelmon nor Cobblemon is installed; contests will have nothing to count");
            return;
        }
        CatchClash.LOGGER.info("Catch Clash is using {}", platform.name());
        platform.listenForCaptures(ContestManager::onCapture);
    }

    @Nullable
    public static Platform get() {
        return active;
    }
}
