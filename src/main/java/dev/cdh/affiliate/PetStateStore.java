package dev.cdh.affiliate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.Properties;

/**
 * Small properties-file store for the hidden fullness value, leftover food and the bowl's desktop position.
 * Persisting the time of the last decay lets a closed kitten get hungry while the app is not running too.
 */
public final class PetStateStore {
    public record State(int satiety, long satietyUpdatedAt, int foodPortions, Integer bowlX, Integer bowlY) {
        public State {
            if (satiety < 0 || satiety > Satiety.MAX) {
                throw new IllegalArgumentException("Invalid satiety: " + satiety);
            }
            if (satietyUpdatedAt < 0) {
                throw new IllegalArgumentException("Invalid satiety update time: " + satietyUpdatedAt);
            }
            if (foodPortions < 0 || foodPortions > FoodBowl.MAX_PORTIONS) {
                throw new IllegalArgumentException("Invalid food portions: " + foodPortions);
            }
            if ((bowlX == null) != (bowlY == null)) {
                throw new IllegalArgumentException("Bowl coordinates must be both present or both absent");
            }
        }

        public static State fresh(long now) {
            return new State(Satiety.MAX, now, 0, null, null);
        }
    }

    private static final String KEY_SATIETY = "satiety";
    private static final String KEY_SATIETY_UPDATED = "satiety.updatedAt";
    private static final String KEY_FOOD_PORTIONS = "food.portions";
    private static final String KEY_BOWL_X = "bowl.x";
    private static final String KEY_BOWL_Y = "bowl.y";

    private final Path file;

    public PetStateStore(Path file) {
        this.file = Objects.requireNonNull(file, "file");
    }

    public static PetStateStore defaultStore() {
        return new PetStateStore(Path.of(System.getProperty("user.home"), ".catppuccino", "state.properties"));
    }

    /**
     * Loads saved state, falling back to a fresh, full kitten for any missing or corrupt field.
     */
    public synchronized State load(long now) {
        State fresh = State.fresh(now);
        if (!Files.isRegularFile(file)) {
            return fresh;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        } catch (IOException | IllegalArgumentException e) {
            return fresh;
        }

        int satiety = readInt(properties, KEY_SATIETY, 0, Satiety.MAX, fresh.satiety());
        long updatedAt = readLong(properties, KEY_SATIETY_UPDATED, fresh.satietyUpdatedAt());
        if (updatedAt < 0 || updatedAt > now) {
            // A future timestamp (for example after a clock change) would freeze decay, so restart it from now.
            updatedAt = now;
        }
        int portions = readInt(properties, KEY_FOOD_PORTIONS, 0, FoodBowl.MAX_PORTIONS, fresh.foodPortions());
        Integer bowlX = readNullableInt(properties, KEY_BOWL_X);
        Integer bowlY = readNullableInt(properties, KEY_BOWL_Y);
        if (bowlX == null) {
            bowlY = null;
        }
        return new State(satiety, updatedAt, portions, bowlX, bowlY);
    }

    /**
     * Saves the state through a sibling temporary file so an interrupted write cannot corrupt the last good state.
     */
    public synchronized void save(State state) throws IOException {
        Objects.requireNonNull(state, "state");
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties properties = new Properties();
        properties.setProperty(KEY_SATIETY, Integer.toString(state.satiety()));
        properties.setProperty(KEY_SATIETY_UPDATED, Long.toString(state.satietyUpdatedAt()));
        properties.setProperty(KEY_FOOD_PORTIONS, Integer.toString(state.foodPortions()));
        if (state.bowlX() != null && state.bowlY() != null) {
            properties.setProperty(KEY_BOWL_X, Integer.toString(state.bowlX()));
            properties.setProperty(KEY_BOWL_Y, Integer.toString(state.bowlY()));
        }

        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(temp)) {
            properties.store(output, "Catppuccino pet state");
        }
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveUnsupported) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static int readInt(Properties properties, String key, int min, int max, int fallback) {
        try {
            int parsed = Integer.parseInt(properties.getProperty(key, "").trim());
            return parsed >= min && parsed <= max ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long readLong(Properties properties, String key, long fallback) {
        try {
            return Long.parseLong(properties.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Integer readNullableInt(Properties properties, String key) {
        try {
            return Integer.valueOf(properties.getProperty(key, "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
