package io.github.whosthatdeveloper.catchclash.platform;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * One freshly caught Pokémon, copied out of the Pokémon mod at the moment of capture. Everything a contest can score
 * or show on a hover card is here, so the rest of the mod never touches Pixelmon or Cobblemon classes.
 *
 * @param species     lower-case species id without a namespace, e.g. {@code magikarp}
 * @param form        the form's name, or an empty string for the base form
 * @param types       lower-case type ids, e.g. {@code [water, flying]}
 * @param ivTotal     the six IVs added up
 * @param ivMax       the highest that total can be (186 on both mods)
 * @param height      how tall it is, in metres: the species' height times its size
 * @param sizeLabel   the mod's own word for its size (Pixelmon's growth such as "Huge"), or null if it has none
 * @param scale       its size multiplier: 1.0 is ordinary
 * @param trainer     the original trainer's UUID, if the mod has already set one; null otherwise
 */
public record CaughtMon(UUID uuid, String species, int dex, String form, List<String> types, boolean shiny, int level,
                        int ivTotal, int ivMax, String nature, String gender, String ball, double height,
                        @Nullable String sizeLabel, double scale, boolean legendary, boolean mythical, boolean ultraBeast,
                        @Nullable UUID trainer) {
}
