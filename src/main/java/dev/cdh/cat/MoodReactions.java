package dev.cdh.cat;

import dev.cdh.feeding.FoodAddedEvent;
import java.util.Objects;

/**
 * Applies mood rewards for events that originate outside the cat, such as a player adding food.
 * Cat-driven interactions (clicking, dragging and finishing a meal) are applied directly by {@link Cat}.
 */
public final class MoodReactions {
    private final Cat cat;

    public MoodReactions(Cat cat) {
        this.cat = Objects.requireNonNull(cat, "cat");
    }

    /**
     * A serving is a new portion actually added to the bowl. When the bowl is full no {@link FoodAddedEvent} is
     * published, so a click that adds nothing cannot be used to farm mood. Feeding is ignored while resting in
     * do-not-disturb mode.
     */
    public void onFoodAdded(FoodAddedEvent event) {
        if (!cat.isDoNotDisturb()) {
            cat.mood().increase(CatMood.FOOD_SERVED_GAIN);
        }
    }
}
