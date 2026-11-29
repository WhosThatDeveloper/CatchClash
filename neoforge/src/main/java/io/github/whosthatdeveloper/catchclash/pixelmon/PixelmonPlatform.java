package io.github.whosthatdeveloper.catchclash.pixelmon;

import com.pixelmonmod.api.pokemon.PokemonSpecificationProxy;
import com.pixelmonmod.pixelmon.Pixelmon;
import com.pixelmonmod.pixelmon.api.events.PokemonReceivedEvent;
import com.pixelmonmod.pixelmon.api.pokemon.Pokemon;
import com.pixelmonmod.pixelmon.api.pokemon.PokemonFactory;
import com.pixelmonmod.pixelmon.api.pokemon.growth.Growth;
import com.pixelmonmod.pixelmon.api.pokemon.species.Species;
import com.pixelmonmod.pixelmon.api.pokemon.type.Type;
import com.pixelmonmod.pixelmon.api.registries.PixelmonSpecies;
import com.pixelmonmod.pixelmon.api.util.helpers.RegistryHelper;
import com.pixelmonmod.pixelmon.init.registry.PixelmonRegistry;
import io.github.whosthatdeveloper.catchclash.CatchClash;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Pixelmon, on NeoForge. */
public final class PixelmonPlatform implements Platform {

    @Nullable
    private Map<String, Species> byId;

    @Override
    public String name() {
        return "Pixelmon";
    }

    @Override
    public void listenForCaptures(BiConsumer<ServerPlayer, CaughtMon> listener) {
        // A thrown ball's catch, in or out of battle, posts this with the POKE_BALL cause just before the Pokémon is
        // stored: after Pixelmon has worked out a "Ditto in disguise" and set the original trainer and ball. Givepokemon,
        // trades, eggs, fossils, starters, PokeLoot and raids never use that cause. Cancelled events never reach us.
        Pixelmon.EVENT_BUS.addListener(EventPriority.LOWEST, false, PokemonReceivedEvent.class, event -> {
            if (!PokemonReceivedEvent.Constants.POKE_BALL.equals(event.getCause()) || event.getPlayer() == null) {
                return;
            }
            try {
                CaughtMon mon = snapshot(event.getPokemon(), null);
                // Run it after the Pokémon is stored, on the next server tick.
                event.getPlayer().server.execute(() -> listener.accept(event.getPlayer(), mon));
            } catch (RuntimeException | LinkageError e) {
                CatchClash.LOGGER.error("Could not read a caught Pokémon", e);
            }
        });
    }

    CaughtMon snapshot(Pokemon pokemon, @Nullable UUID trainer) {
        List<String> types = new ArrayList<>();
        for (Holder<Type> type : pokemon.getTypes()) {
            type.unwrapKey().ifPresent(key -> types.add(key.location().getPath()));
        }
        Species species = pokemon.getSpecies();
        String growth = null;
        try {
            Holder<Growth> holder = pokemon.getGrowth();
            if (holder != null) {
                growth = holder.unwrapKey().map(k -> pretty(k.location().getPath())).orElseGet(() -> {
                    // getGrowth() hands back a direct holder, so look the key up in the registry.
                    ResourceLocation key = RegistryHelper.getKey(PixelmonRegistry.GROWTH_REGISTRY, holder.value());
                    return key != null ? pretty(key.getPath()) : null;
                });
            }
        } catch (RuntimeException e) {
            // Growths are a datapack registry; a broken pack shouldn't stop the catch counting.
        }
        boolean legendary = pokemon.isLegendary(true);
        return new CaughtMon(pokemon.getUUID(), id(species), species.getDex(), pokemon.getFormName(), List.copyOf(types),
                pokemon.isShiny(), pokemon.getPokemonLevel(), pokemon.getIVs().getTotal(), 186,
                pokemon.getNature().name().toLowerCase(Locale.ROOT), pokemon.getGender().name().toLowerCase(Locale.ROOT),
                pokemon.getBall().getName(), height(pokemon), growth, pokemon.getRenderScale(),
                legendary, pokemon.isMythical(), pokemon.isUltraBeast(),
                trainer != null ? trainer : pokemon.getOriginalTrainerUUID());
    }

    /**
     * The height players see: the form's height in metres times its render scale. Pixelmon's raw size value can run
     * far past the species' normal range for Pokémon given a forced growth, but the render scale is clamped, so this
     * stays believable.
     */
    private static double height(Pokemon pokemon) {
        double base = pokemon.getForm().getDimensions() != null ? pokemon.getForm().getDimensions().getHeight() : 1.0;
        return base * pokemon.getRenderScale();
    }

    /** Pixelmon names species in English ("Mr. Mime"); the id is that, lower case, letters and digits only. */
    private static String id(Species species) {
        return species.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String pretty(String id) {
        return id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
    }

    @Nullable
    private Species find(String id) {
        if (byId == null) {
            Map<String, Species> map = new HashMap<>();
            for (Species species : PixelmonSpecies.getAll()) {
                map.put(id(species), species);
            }
            byId = map;
        }
        return byId.get(id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
    }

    @Override
    public Component speciesName(String species) {
        Species found = find(species);
        return found != null ? found.getNameTranslation() : Component.literal(species);
    }

    @Override
    public Component typeName(String type) {
        Holder<Type> found = Type.find(type);
        return found != null ? found.value().name() : Component.literal(type);
    }

    @Override
    public List<String> species() {
        List<String> out = new ArrayList<>();
        for (Species species : PixelmonSpecies.getAll()) {
            out.add(id(species));
        }
        return out;
    }

    @Override
    public List<String> types() {
        List<String> out = new ArrayList<>();
        for (Type type : RegistryHelper.getAll(PixelmonRegistry.TYPE_REGISTRY)) {
            ResourceLocation key = RegistryHelper.getKey(PixelmonRegistry.TYPE_REGISTRY, type);
            if (key != null) {
                out.add(key.getPath());
            }
        }
        return out;
    }

    @Override
    public String ballItem(String ball) {
        // Pixelmon has one Poké Ball item; the kind is a data component.
        return "pixelmon:poke_ball[pixelmon:poke_ball=\"" + ball + "\"]";
    }

    @Override
    @Nullable
    public CaughtMon sample(String species, int level, boolean shiny) {
        Species found = find(species);
        if (found == null) {
            return null;
        }
        Pokemon pokemon = PokemonFactory.create(PokemonSpecificationProxy.create(found.getName() + " lvl:" + level + (shiny ? " shiny" : "")).get());
        return snapshot(pokemon, null);
    }
}
