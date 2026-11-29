package io.github.whosthatdeveloper.catchclash.contest;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.Map;

/** The colours everything shares, so the boss bar, sidebar, chat and hover cards read as one thing. */
public final class Style {

    public static final int ACCENT = 0xFFB52E;
    public static final int ACCENT_DARK = 0xE0731F;
    public static final int TEXT = 0xF2EEE6;
    public static final int MUTED = 0x9A968E;
    public static final int GOOD = 0x7BD88F;
    public static final int BAD = 0xF0727A;
    public static final int GOLD = 0xFFD23F;
    public static final int SILVER = 0xC9D1D9;
    public static final int BRONZE = 0xD9925B;
    public static final int SHINY = 0xFFE680;
    public static final int RECORD = 0xFF6FD8;

    private static final Map<String, Integer> TYPES = Map.ofEntries(
            Map.entry("normal", 0xC6C6A7), Map.entry("fire", 0xF5934C), Map.entry("water", 0x6FA0F5),
            Map.entry("electric", 0xFAD443), Map.entry("grass", 0x8FD46A), Map.entry("ice", 0x9ADCDC),
            Map.entry("fighting", 0xD4524C), Map.entry("poison", 0xB667B6), Map.entry("ground", 0xE5C77A),
            Map.entry("flying", 0xB4A1F5), Map.entry("psychic", 0xFA7BA1), Map.entry("bug", 0xB8C933),
            Map.entry("rock", 0xC9B358), Map.entry("ghost", 0x8F7BB8), Map.entry("dragon", 0x8B6BFA),
            Map.entry("dark", 0x8F7766), Map.entry("steel", 0xC4C4DB), Map.entry("fairy", 0xF2A7C4),
            Map.entry("stellar", 0x7FD6E8));

    private Style() {
    }

    public static int typeColour(String type) {
        return TYPES.getOrDefault(type, TEXT);
    }

    public static int placeColour(int place) {
        return switch (place) {
            case 1 -> GOLD;
            case 2 -> SILVER;
            case 3 -> BRONZE;
            default -> TEXT;
        };
    }

    /** "1st", "2nd", "3rd", "4th"... in the place's colour. */
    public static MutableComponent place(int place) {
        String suffix;
        if (place % 100 >= 11 && place % 100 <= 13) {
            suffix = "th";
        } else {
            suffix = switch (place % 10) {
                case 1 -> "st";
                case 2 -> "nd";
                case 3 -> "rd";
                default -> "th";
            };
        }
        return Component.literal(place + suffix).withColor(placeColour(place)).withStyle(ChatFormatting.BOLD);
    }

    public static MutableComponent colour(Component text, int colour) {
        return text.copy().withStyle(s -> s.withColor(TextColor.fromRgb(colour)));
    }

    public static MutableComponent text(String literal, int colour) {
        return Component.literal(literal).withColor(colour);
    }

    /** "12:05" or "1:02:05". */
    public static String clock(long millis) {
        long seconds = Math.max(0, (millis + 999) / 1000);
        long h = seconds / 3600, m = seconds / 60 % 60, s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%d:%02d", m, s);
    }

    /** "1h 30m", "20m", "45s". */
    public static String duration(long millis) {
        long seconds = Math.max(0, millis / 1000);
        long h = seconds / 3600, m = seconds / 60 % 60, s = seconds % 60;
        StringBuilder out = new StringBuilder();
        if (h > 0) {
            out.append(h).append("h ");
        }
        if (m > 0) {
            out.append(m).append("m ");
        }
        if (s > 0 && h == 0) {
            out.append(s).append("s");
        }
        return out.toString().trim().isEmpty() ? "0s" : out.toString().trim();
    }

    /** Reads "20m", "1h30m", "90s", "1h 15m" or a bare number of minutes. Returns -1 if it can't. */
    public static long parseDuration(String text) {
        String s = text.trim().toLowerCase().replace(" ", "");
        if (s.isEmpty()) {
            return -1;
        }
        if (s.chars().allMatch(Character::isDigit)) {
            return Long.parseLong(s) * 60_000L;
        }
        long total = 0;
        long number = -1;
        for (char ch : s.toCharArray()) {
            if (Character.isDigit(ch)) {
                number = (number < 0 ? 0 : number * 10) + (ch - '0');
            } else {
                if (number < 0) {
                    return -1;
                }
                long unit = switch (ch) {
                    case 'h' -> 3_600_000L;
                    case 'm' -> 60_000L;
                    case 's' -> 1_000L;
                    default -> -1;
                };
                if (unit < 0) {
                    return -1;
                }
                total += number * unit;
                number = -1;
            }
        }
        return number >= 0 ? -1 : total;
    }
}
