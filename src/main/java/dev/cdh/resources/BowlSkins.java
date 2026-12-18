package dev.cdh.resources;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Human-readable names and random-selection helpers for the bowl skins discovered from sprite resources.
 */
public final class BowlSkins {
    private BowlSkins() {
    }

    public static String displayName(String bowlType) {
        Objects.requireNonNull(bowlType, "bowlType");
        return switch (bowlType) {
            case "lavender" -> "Lavender";
            case "mint" -> "Mint";
            case "pumpkin" -> "Pumpkin";
            case "sakura" -> "Sakura";
            default -> prettify(bowlType);
        };
    }

    /** Picks an available bowl other than {@code current} when there is more than one choice. */
    public static String randomOtherThan(List<String> availableBowls, String current) {
        Objects.requireNonNull(availableBowls, "availableBowls");
        if (availableBowls.isEmpty()) {
            throw new IllegalArgumentException("At least one bowl must be available");
        }
        if (availableBowls.size() == 1) {
            return availableBowls.getFirst();
        }
        String selected;
        do {
            selected = availableBowls.get(ThreadLocalRandom.current().nextInt(availableBowls.size()));
        } while (selected.equals(current));
        return selected;
    }

    private static String prettify(String bowlType) {
        String[] words = bowlType.split("_+");
        StringBuilder result = new StringBuilder(bowlType.length());
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(word.substring(0, 1).toUpperCase(Locale.ROOT))
                    .append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return result.isEmpty() ? bowlType : result.toString();
    }
}
