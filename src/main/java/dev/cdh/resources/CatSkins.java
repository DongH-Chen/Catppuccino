package dev.cdh.resources;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Human-readable names and random-selection helpers for the skins discovered from sprite resources.
 */
public final class CatSkins {
    private CatSkins() {
    }

    public static String displayName(String catType) {
        Objects.requireNonNull(catType, "catType");
        return switch (catType) {
            case "calico_cat" -> "Calico Cat";
            case "grey_tabby_cat" -> "Grey Tabby Cat";
            case "orange_cat" -> "Orange Cat";
            case "white_cat" -> "White Cat";
            default -> prettify(catType);
        };
    }

    /** Picks an available skin other than {@code current} when there is more than one choice. */
    public static String randomOtherThan(List<String> availableSkins, String current) {
        Objects.requireNonNull(availableSkins, "availableSkins");
        if (availableSkins.isEmpty()) {
            throw new IllegalArgumentException("At least one skin must be available");
        }
        if (availableSkins.size() == 1) {
            return availableSkins.getFirst();
        }
        String selected;
        do {
            selected = availableSkins.get(ThreadLocalRandom.current().nextInt(availableSkins.size()));
        } while (selected.equals(current));
        return selected;
    }

    private static String prettify(String catType) {
        String[] words = catType.split("_+");
        StringBuilder result = new StringBuilder(catType.length());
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
        return result.isEmpty() ? catType : result.toString();
    }
}
