package io.github.whosthatdeveloper.catchclash.contest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.whosthatdeveloper.catchclash.core.Lang;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which catches a contest counts, from the {@code "filter"} object of a contest file. Every part is optional; an empty
 * filter counts every catch.
 *
 * @param species   only these species (any of them)
 * @param types     only Pokémon with at least one of these types
 * @param exclude   never these species
 * @param shinyOnly only shinies
 * @param special   {@code any}, {@code only} (legendary, mythical or Ultra Beast only) or {@code exclude}
 */
public record Filter(List<String> species, List<String> types, List<String> exclude, boolean shinyOnly,
                     int minLevel, int maxLevel, String special) {

    public static final Filter NONE = new Filter(List.of(), List.of(), List.of(), false, 1, Integer.MAX_VALUE, "any");

    /** The reason a catch doesn't count, or null if it does. */
    @Nullable
    public Component reject(CaughtMon mon) {
        if (!species.isEmpty() && !species.contains(mon.species())) {
            return Lang.tr("catchclash.reject.species", speciesList(species));
        }
        if (exclude.contains(mon.species())) {
            return Lang.tr("catchclash.reject.excluded", name(mon.species()));
        }
        if (!types.isEmpty() && mon.types().stream().noneMatch(types::contains)) {
            return Lang.tr("catchclash.reject.type", typeList());
        }
        if (shinyOnly && !mon.shiny()) {
            return Lang.tr("catchclash.reject.shiny");
        }
        if (mon.level() < minLevel) {
            return Lang.tr("catchclash.reject.min_level", minLevel);
        }
        if (mon.level() > maxLevel) {
            return Lang.tr("catchclash.reject.max_level", maxLevel);
        }
        boolean isSpecial = mon.legendary() || mon.mythical() || mon.ultraBeast();
        if (special.equals("only") && !isSpecial) {
            return Lang.tr("catchclash.reject.special_only");
        }
        if (special.equals("exclude") && isSpecial) {
            return Lang.tr("catchclash.reject.special_excluded");
        }
        return null;
    }

    /** "Water or Ice types", "Magikarp", "shinies"... for the start announcement and the sidebar. Null if empty. */
    @Nullable
    public Component describe() {
        List<Component> parts = new ArrayList<>();
        if (!species.isEmpty()) {
            parts.add(speciesList(species));
        }
        if (!types.isEmpty()) {
            parts.add(Lang.tr(types.size() == 1 ? "catchclash.filter.type" : "catchclash.filter.types", typeList()));
        }
        if (shinyOnly) {
            parts.add(Lang.tr("catchclash.filter.shiny"));
        }
        if (minLevel > 1 && maxLevel < Integer.MAX_VALUE) {
            parts.add(Lang.tr("catchclash.filter.levels", minLevel, maxLevel));
        } else if (minLevel > 1) {
            parts.add(Lang.tr("catchclash.filter.min_level", minLevel));
        } else if (maxLevel < Integer.MAX_VALUE) {
            parts.add(Lang.tr("catchclash.filter.max_level", maxLevel));
        }
        if (special.equals("only")) {
            parts.add(Lang.tr("catchclash.filter.special_only"));
        } else if (special.equals("exclude")) {
            parts.add(Lang.tr("catchclash.filter.special_excluded"));
        }
        if (!exclude.isEmpty()) {
            parts.add(Lang.tr("catchclash.filter.exclude", speciesList(exclude)));
        }
        return parts.isEmpty() ? null : join(parts, Component.literal(", "));
    }

    private Component typeList() {
        List<Component> names = new ArrayList<>();
        Platform platform = Platforms.get();
        for (String type : types) {
            names.add(platform != null ? platform.typeName(type).copy().withColor(Style.typeColour(type)) : Component.literal(type));
        }
        return join(names, Lang.tr("catchclash.or"));
    }

    private static Component speciesList(List<String> ids) {
        List<Component> names = new ArrayList<>();
        int shown = Math.min(ids.size(), 4);
        for (int i = 0; i < shown; i++) {
            names.add(name(ids.get(i)));
        }
        if (ids.size() > shown) {
            names.add(Lang.tr("catchclash.and_more", ids.size() - shown));
        }
        return join(names, Lang.tr("catchclash.or"));
    }

    private static Component name(String species) {
        Platform platform = Platforms.get();
        return platform != null ? platform.speciesName(species) : Component.literal(species);
    }

    static MutableComponent join(List<Component> parts, Component separator) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(separator);
            }
            out.append(parts.get(i));
        }
        return out;
    }

    public static Filter parse(@Nullable JsonElement element, List<String> problems) {
        if (element == null || !element.isJsonObject()) {
            return NONE;
        }
        JsonObject json = element.getAsJsonObject();
        String special = json.has("legendary") ? json.get("legendary").getAsString().toLowerCase(Locale.ROOT) : "any";
        if (!List.of("any", "only", "exclude").contains(special)) {
            problems.add("filter.legendary must be \"any\", \"only\" or \"exclude\", not \"" + special + "\"");
            special = "any";
        }
        return new Filter(ids(json, "species", problems, true), ids(json, "types", problems, false),
                ids(json, "exclude_species", problems, true),
                json.has("shiny_only") && json.get("shiny_only").getAsBoolean(),
                json.has("min_level") ? json.get("min_level").getAsInt() : 1,
                json.has("max_level") ? json.get("max_level").getAsInt() : Integer.MAX_VALUE,
                special);
    }

    private static List<String> ids(JsonObject json, String key, List<String> problems, boolean species) {
        List<String> out = new ArrayList<>();
        JsonElement element = json.get(key);
        if (element == null) {
            return out;
        }
        JsonArray array = element.isJsonArray() ? element.getAsJsonArray() : new JsonArray();
        if (element.isJsonPrimitive()) {
            array.add(element);
        }
        Platform platform = Platforms.get();
        for (JsonElement e : array) {
            String id = normalise(e.getAsString());
            List<String> known = platform == null ? List.of() : species ? platform.species() : platform.types();
            if (!known.isEmpty() && !known.contains(id)) {
                problems.add("unknown " + (species ? "species" : "type") + " \"" + id + "\" in filter." + key);
            }
            out.add(id);
        }
        return List.copyOf(out);
    }

    /** "Mr. Mime" or "pixelmon:Mr_Mime" to "mrmime"-style ids are left to the platform; this only trims and lower-cases. */
    public static String normalise(String id) {
        String out = id.trim().toLowerCase(Locale.ROOT);
        int colon = out.indexOf(':');
        return colon >= 0 ? out.substring(colon + 1) : out;
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        if (!species.isEmpty()) {
            json.add("species", array(species));
        }
        if (!types.isEmpty()) {
            json.add("types", array(types));
        }
        if (!exclude.isEmpty()) {
            json.add("exclude_species", array(exclude));
        }
        if (shinyOnly) {
            json.addProperty("shiny_only", true);
        }
        if (minLevel > 1) {
            json.addProperty("min_level", minLevel);
        }
        if (maxLevel < Integer.MAX_VALUE) {
            json.addProperty("max_level", maxLevel);
        }
        if (!special.equals("any")) {
            json.addProperty("legendary", special);
        }
        return json;
    }

    private static JsonArray array(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }
}
