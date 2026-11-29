package io.github.whosthatdeveloper.catchclash.contest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One kind of contest, read from {@code config/catchclash/contests/<id>.json}.
 *
 * @param id             the file name without .json
 * @param durationMillis how long it runs unless the start command says otherwise
 * @param scheduled      whether the schedule may pick it
 * @param endOnFirst     end as soon as anyone scores (for "first shiny wins")
 * @param minPlayers     fewer players than this with a score: no rewards
 */
public record ContestDef(String id, String name, String description, Metric metric, Filter filter, long durationMillis,
                         boolean scheduled, boolean endOnFirst, int minPlayers, BossEvent.BossBarColor colour,
                         List<Reward> rewards) {

    /**
     * Commands run for the players whose place is in {@code from..to}. {@code to} is {@link Integer#MAX_VALUE} for
     * "every player who scored".
     */
    public record Reward(int from, int to, List<String> commands) {

        public boolean covers(int place) {
            return place >= from && place <= to;
        }

        static Reward parse(JsonObject json, List<String> problems) {
            String ranks = json.has("places") ? json.get("places").getAsString() : json.has("ranks") ? json.get("ranks").getAsString() : "all";
            int from;
            int to;
            ranks = ranks.trim().toLowerCase(Locale.ROOT);
            try {
                if (ranks.equals("all") || ranks.equals("participants") || ranks.equals("everyone")) {
                    from = 1;
                    to = Integer.MAX_VALUE;
                } else if (ranks.endsWith("+")) {
                    from = Integer.parseInt(ranks.substring(0, ranks.length() - 1));
                    to = Integer.MAX_VALUE;
                } else if (ranks.contains("-")) {
                    from = Integer.parseInt(ranks.substring(0, ranks.indexOf('-')).trim());
                    to = Integer.parseInt(ranks.substring(ranks.indexOf('-') + 1).trim());
                } else {
                    from = to = Integer.parseInt(ranks);
                }
            } catch (NumberFormatException e) {
                problems.add("reward places \"" + ranks + "\" should look like \"1\", \"2-3\", \"4+\" or \"all\"");
                from = 1;
                to = 0;
            }
            List<String> commands = new ArrayList<>();
            JsonElement list = json.get("commands");
            if (list != null && list.isJsonArray()) {
                list.getAsJsonArray().forEach(e -> commands.add(e.getAsString()));
            } else if (list != null) {
                commands.add(list.getAsString());
            }
            return new Reward(from, to, List.copyOf(commands));
        }

        JsonObject toJson() {
            JsonObject json = new JsonObject();
            json.addProperty("places", to == Integer.MAX_VALUE ? (from == 1 ? "all" : from + "+") : from == to ? String.valueOf(from) : from + "-" + to);
            JsonArray array = new JsonArray();
            commands.forEach(array::add);
            json.add("commands", array);
            return json;
        }
    }

    public Component title() {
        return Component.literal(name);
    }

    /** Parses a contest file. Problems that make it unusable throw; smaller ones are added to {@code problems}. */
    public static ContestDef parse(String id, JsonObject json, List<String> problems) {
        String metricId = json.has("metric") ? json.get("metric").getAsString() : "";
        Metric metric = Metric.byId(metricId);
        if (metric == null) {
            throw new IllegalArgumentException("\"metric\" must be one of size, iv_total, level, catches, species or shiny, not \"" + metricId + "\"");
        }
        String name = json.has("name") ? json.get("name").getAsString() : id;
        String description = json.has("description") ? json.get("description").getAsString() : "";
        long duration = 20 * 60_000L;
        if (json.has("duration")) {
            duration = Style.parseDuration(json.get("duration").getAsString());
            if (duration <= 0) {
                problems.add("\"duration\" should look like \"20m\" or \"1h30m\"; using 20m");
                duration = 20 * 60_000L;
            }
        }
        BossEvent.BossBarColor colour = BossEvent.BossBarColor.YELLOW;
        if (json.has("color") || json.has("colour")) {
            String c = (json.has("color") ? json.get("color") : json.get("colour")).getAsString();
            BossEvent.BossBarColor parsed = BossEvent.BossBarColor.byName(c.toLowerCase(Locale.ROOT));
            if (parsed == null || !parsed.getName().equalsIgnoreCase(c)) {
                problems.add("\"color\" should be pink, blue, red, green, yellow, purple or white");
            } else {
                colour = parsed;
            }
        }
        List<Reward> rewards = new ArrayList<>();
        JsonElement rewardList = json.get("rewards");
        if (rewardList != null && rewardList.isJsonArray()) {
            for (JsonElement e : rewardList.getAsJsonArray()) {
                if (e.isJsonObject()) {
                    rewards.add(Reward.parse(e.getAsJsonObject(), problems));
                }
            }
        }
        return new ContestDef(id, name, description, metric, Filter.parse(json.get("filter"), problems), duration,
                !json.has("scheduled") || json.get("scheduled").getAsBoolean(),
                json.has("end_on_first") ? json.get("end_on_first").getAsBoolean() : metric == Metric.SHINY,
                json.has("min_players") ? Math.max(1, json.get("min_players").getAsInt()) : 1,
                colour, List.copyOf(rewards));
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("name", name);
        json.addProperty("description", description);
        json.addProperty("metric", metric.id());
        JsonObject filterJson = filter.toJson();
        if (!filterJson.isEmpty()) {
            json.add("filter", filterJson);
        }
        json.addProperty("duration", Style.duration(durationMillis).replace(" ", ""));
        json.addProperty("scheduled", scheduled);
        if (endOnFirst) {
            json.addProperty("end_on_first", true);
        }
        if (minPlayers > 1) {
            json.addProperty("min_players", minPlayers);
        }
        json.addProperty("color", colour.getName());
        JsonArray array = new JsonArray();
        rewards.forEach(r -> array.add(r.toJson()));
        json.add("rewards", array);
        return json;
    }

    @Nullable
    public Component filterText() {
        return filter.describe();
    }
}
