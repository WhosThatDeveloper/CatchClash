package io.github.whosthatdeveloper.catchclash.cobblemon;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.pokemon.labels.CobblemonPokemonLabels;
import com.cobblemon.mod.common.api.pokemon.stats.Stat;
import com.cobblemon.mod.common.api.pokemon.stats.Stats;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.api.types.ElementalTypes;
import com.cobblemon.mod.common.pokemon.OriginalTrainerType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Cobblemon, on NeoForge or Fabric. Its classes are the same on both, so this lives in the shared code. */
public final class CobblemonPlatform implements Platform {

    /** Stands in for "someone else" when a Pokémon's original trainer is an NPC. */
    private static final UUID NOT_A_PLAYER = new UUID(0, 0);

    @Override
    public String name() {
        return "Cobblemon";
    }

    @Override
    public void listenForCaptures(BiConsumer<ServerPlayer, CaughtMon> listener) {
        // Posted only from a thrown ball's successful shake, on the server thread, after the Pokémon is stored and
        // its original trainer is set. Givepokemon, starters, trades and fossils never post it.
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.LOWEST, event -> {
            try {
                Pokemon pokemon = event.getPokemon();
                if (pokemon.getStoreCoordinates().get() == null) {
                    return; // The party and PC were full, so the Pokémon wasn't kept.
                }
                listener.accept(event.getPlayer(), snapshot(pokemon));
            } catch (RuntimeException | LinkageError e) {
                CatchClash.LOGGER.error("Could not read a caught Pokémon", e);
            }
        });
    }

    static CaughtMon snapshot(Pokemon pokemon) {
        List<String> types = new ArrayList<>();
        for (ElementalType type : pokemon.getTypes()) {
            types.add(type.getName().toLowerCase(Locale.ROOT));
        }
        int ivs = 0;
        for (Stat stat : Stats.Companion.getPERMANENT()) {
            Integer value = pokemon.getIvs().get(stat);
            ivs += value != null ? value : 0;
        }
        Species species = pokemon.getSpecies();
        double scale = pokemon.getEffectiveScale();
        // Cobblemon gives heights in decimetres.
        double height = pokemon.getForm().getHeight() / 10.0 * scale;
        UUID trainer = null;
        if (pokemon.getOriginalTrainerType() == OriginalTrainerType.PLAYER) {
            try {
                trainer = UUID.fromString(pokemon.getOriginalTrainer());
            } catch (IllegalArgumentException | NullPointerException e) {
                trainer = NOT_A_PLAYER;
            }
        } else if (pokemon.getOriginalTrainerType() == OriginalTrainerType.NPC) {
            trainer = NOT_A_PLAYER;
        }
        String size = pokemon.isAlpha() ? "Alpha" : switch (pokemon.getSizeCategory()) {
            case XS -> "Extra small";
            case S -> "Small";
            case M -> "Medium";
            case L -> "Large";
            case XL -> "Extra large";
            default -> pokemon.getSizeCategory().name();
        };
        return new CaughtMon(pokemon.getUuid(), species.getResourceIdentifier().getPath(), species.getNationalPokedexNumber(),
                pokemon.getForm().getName(), List.copyOf(types), pokemon.getShiny(), pokemon.getLevel(), ivs, 186,
                pokemon.getNature().getName().getPath(), pokemon.getGender().name().toLowerCase(Locale.ROOT),
                pokemon.getCaughtBall().getName().getPath(), height, size, scale,
                pokemon.hasLabels(CobblemonPokemonLabels.LEGENDARY), pokemon.hasLabels(CobblemonPokemonLabels.MYTHICAL),
                pokemon.hasLabels(CobblemonPokemonLabels.ULTRA_BEAST), trainer);
    }

    @Override
    public Component speciesName(String species) {
        Species found = PokemonSpecies.getByName(species);
        return found != null ? found.getTranslatedName() : Component.literal(species);
    }

    @Override
    public Component typeName(String type) {
        ElementalType found = ElementalTypes.get(type);
        return found != null ? found.getDisplayName() : Component.literal(type);
    }

    @Override
    public List<String> species() {
        List<String> out = new ArrayList<>();
        for (Species species : PokemonSpecies.getImplemented()) {
            out.add(species.getResourceIdentifier().getPath());
        }
        return out;
    }

    @Override
    public List<String> types() {
        List<String> out = new ArrayList<>();
        for (ElementalType type : ElementalTypes.all()) {
            out.add(type.getName().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    @Override
    public String ballItem(String ball) {
        return "cobblemon:" + ball;
    }

    @Override
    @Nullable
    public CaughtMon sample(String species, int level, boolean shiny) {
        if (PokemonSpecies.getByName(species) == null) {
            return null;
        }
        Pokemon pokemon = PokemonProperties.Companion.parse(species + " level=" + level + (shiny ? " shiny=yes" : "")).create();
        return snapshot(pokemon);
    }
}
