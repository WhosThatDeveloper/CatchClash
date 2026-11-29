package io.github.whosthatdeveloper.catchclash.platform;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/** A Pokémon mod: Pixelmon or Cobblemon. Only one is active, picked at startup from what is installed. */
public interface Platform {

    String name();

    /**
     * Calls {@code listener} on the server thread for every wild Pokémon a player catches with a thrown ball. Nothing
     * else may call it: not Pokémon given by command, traded, hatched, revived, chosen as a starter or won in a raid.
     */
    void listenForCaptures(BiConsumer<ServerPlayer, CaughtMon> listener);

    /** The species' name in the player's language, from a lower-case id such as {@code pikachu}. */
    Component speciesName(String species);

    /** The type's name in the player's language, from a lower-case id such as {@code water}. */
    Component typeName(String type);

    /** Every species id, lower case, for command suggestions and checking contest files. */
    List<String> species();

    /** Every type id, lower case. */
    List<String> types();

    /**
     * The item, as written in a /give command, for a Poké Ball by its id ({@code ultra_ball}). Used by the
     * {@code {ball:ultra_ball}} reward placeholder, as the two mods name their balls differently.
     */
    String ballItem(String ball);

    /** A made-up wild Pokémon of that species, for {@code /catchclash debug}. Null if the species is unknown. */
    @Nullable
    CaughtMon sample(String species, int level, boolean shiny);
}
