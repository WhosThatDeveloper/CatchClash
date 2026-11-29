package io.github.whosthatdeveloper.catchclash;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What both loaders share: the mod id and the log. */
public final class CatchClash {

    public static final String MOD_ID = "catchclash";
    public static final Logger LOGGER = LoggerFactory.getLogger("Catch Clash");

    /** Set with {@code -Dcatchclash.debug=true}: turns on {@code /catchclash debug}, for testing and demo screenshots. */
    public static final boolean DEBUG = Boolean.getBoolean("catchclash.debug");

    private CatchClash() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
