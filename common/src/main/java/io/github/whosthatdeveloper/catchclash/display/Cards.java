package io.github.whosthatdeveloper.catchclash.display;

import io.github.whosthatdeveloper.catchclash.contest.Metric;
import io.github.whosthatdeveloper.catchclash.contest.Style;
import io.github.whosthatdeveloper.catchclash.core.Lang;
import io.github.whosthatdeveloper.catchclash.platform.CaughtMon;
import io.github.whosthatdeveloper.catchclash.platform.Platform;
import io.github.whosthatdeveloper.catchclash.platform.Platforms;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** The hover cards: a Pokémon's details, shown when a player points at its name in chat. */
public final class Cards {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ROOT);

    private Cards() {
    }

    public static Component species(String id) {
        Platform platform = Platforms.get();
        return platform != null ? platform.speciesName(id) : Component.literal(id);
    }

    /** The species' name, in gold with a sparkle if shiny, that shows the card on hover. */
    public static MutableComponent name(CaughtMon mon, @Nullable String trainer, long date) {
        MutableComponent name = species(mon.species()).copy();
        if (mon.shiny()) {
            name = Component.literal("✦ ").append(name).withColor(Style.SHINY);
        } else {
            name = name.withColor(Style.TEXT);
        }
        Component card = card(mon, trainer, date);
        return name.withStyle(s -> s.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, card)));
    }

    /** Wraps any text so that it shows {@code card} on hover. */
    public static MutableComponent hover(MutableComponent text, Component card) {
        return text.withStyle(s -> s.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, card)));
    }

    public static Component card(CaughtMon mon, @Nullable String trainer, long date) {
        Platform platform = Platforms.get();
        MutableComponent out = Component.empty();
        MutableComponent title = species(mon.species()).copy().withStyle(ChatFormatting.BOLD).withColor(mon.shiny() ? Style.SHINY : Style.ACCENT);
        if (mon.shiny()) {
            title = Component.literal("✦ ").append(title).withColor(Style.SHINY);
        }
        out.append(title);
        if (mon.dex() > 0) {
            out.append(Style.text("  #" + String.format("%03d", mon.dex()), Style.MUTED));
        }
        if (!mon.form().isEmpty() && !mon.form().equalsIgnoreCase("base") && !mon.form().equalsIgnoreCase("normal")) {
            out.append(Component.literal("\n")).append(Style.text(pretty(mon.form()), Style.MUTED));
        }
        // Types
        out.append(Component.literal("\n"));
        List<String> types = mon.types();
        for (int i = 0; i < types.size(); i++) {
            if (i > 0) {
                out.append(Style.text(" · ", Style.MUTED));
            }
            Component typeName = platform != null ? platform.typeName(types.get(i)) : Component.literal(types.get(i));
            out.append(typeName.copy().withColor(Style.typeColour(types.get(i))));
        }
        out.append(Component.literal("\n"));
        out.append(line("catchclash.card.level", Style.text(String.valueOf(mon.level()), Style.TEXT)));
        out.append(Component.literal("\n"));
        MutableComponent size = Lang.tr("catchclash.score.size", String.format(Locale.ROOT, "%.2f", mon.height())).withColor(Style.TEXT);
        if (mon.sizeLabel() != null && !mon.sizeLabel().isEmpty()) {
            size.append(Style.text(" (" + mon.sizeLabel() + ")", Style.MUTED));
        }
        out.append(line("catchclash.card.size", size));
        out.append(Component.literal("\n"));
        int percent = mon.ivMax() > 0 ? Math.round(mon.ivTotal() * 100f / mon.ivMax()) : 0;
        out.append(line("catchclash.card.ivs", Style.text(mon.ivTotal() + "/" + mon.ivMax() + " (" + percent + "%)", ivColour(percent))));
        out.append(Component.literal("\n"));
        out.append(line("catchclash.card.nature", Style.text(pretty(mon.nature()), Style.TEXT)));
        if (!mon.gender().isEmpty()) {
            out.append(Component.literal("  ")).append(gender(mon.gender()));
        }
        out.append(Component.literal("\n"));
        out.append(line("catchclash.card.ball", ballName(mon.ball()).withColor(Style.TEXT)));
        if (mon.legendary() || mon.mythical() || mon.ultraBeast()) {
            String key = mon.mythical() ? "catchclash.card.mythical" : mon.ultraBeast() ? "catchclash.card.ultra_beast" : "catchclash.card.legendary";
            out.append(Component.literal("\n")).append(Lang.tr(key).withColor(Style.RECORD));
        }
        if (trainer != null) {
            out.append(Component.literal("\n\n"));
            out.append(Lang.tr("catchclash.card.caught_by", Style.text(trainer, Style.ACCENT),
                    Style.text(DATE.format(Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault())), Style.MUTED)).withColor(Style.MUTED));
        }
        return out;
    }

    /** The card for a counting contest: how many, and which species. */
    public static Component tally(Metric metric, int catches, List<String> species, @Nullable CaughtMon best) {
        MutableComponent out = Component.empty();
        out.append(Lang.tr("catchclash.card.catches", Style.text(String.valueOf(catches), Style.TEXT)).withColor(Style.MUTED));
        out.append(Component.literal("\n"));
        out.append(Lang.tr("catchclash.card.species_count", Style.text(String.valueOf(species.size()), Style.TEXT)).withColor(Style.MUTED));
        if (!species.isEmpty()) {
            out.append(Component.literal("\n"));
            int shown = Math.min(species.size(), 12);
            for (int i = 0; i < shown; i++) {
                out.append(Component.literal(i % 4 == 0 ? "\n " : ", ").withColor(Style.MUTED));
                out.append(species(species.get(i)).copy().withColor(Style.TEXT));
            }
            if (species.size() > shown) {
                out.append(Component.literal("\n ")).append(Lang.tr("catchclash.and_more", species.size() - shown).withColor(Style.MUTED));
            }
        }
        if (metric == Metric.SHINY && best != null) {
            out.append(Component.literal("\n\n")).append(card(best, null, 0));
        }
        return out;
    }

    private static MutableComponent line(String key, Component value) {
        return Lang.tr(key, value).withColor(Style.MUTED);
    }

    private static Component gender(String gender) {
        return switch (gender.toLowerCase(Locale.ROOT)) {
            case "male" -> Style.text("♂", 0x6FA8F5);
            case "female" -> Style.text("♀", 0xF57FA8);
            default -> Component.empty();
        };
    }

    private static int ivColour(int percent) {
        if (percent >= 90) {
            return Style.GOLD;
        }
        if (percent >= 70) {
            return Style.GOOD;
        }
        return Style.TEXT;
    }

    /** The ball's item name in the player's language ("Poké Ball"), from Pixelmon's or Cobblemon's own lang file. */
    private static MutableComponent ballName(String ball) {
        Platform platform = Platforms.get();
        String namespace = platform != null ? platform.name().toLowerCase(Locale.ROOT) : "minecraft";
        return Component.translatableWithFallback("item." + namespace + "." + ball.toLowerCase(Locale.ROOT), pretty(ball));
    }

    /** "master_ball" or "MASTER_BALL" to "Master Ball". */
    public static String pretty(String id) {
        String s = id;
        int colon = s.indexOf(':');
        if (colon >= 0) {
            s = s.substring(colon + 1);
        }
        StringBuilder out = new StringBuilder();
        for (String word : s.replace('-', '_').split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }
}
