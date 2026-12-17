package dev.cdh.affiliate;

/**
 * Published asynchronously when a meal has been completed and its portion consumed.
 *
 * @param remainingPortions portions left in the bowl after the meal
 */
public record MealFinishedEvent(int remainingPortions) {
    public MealFinishedEvent {
        if (remainingPortions < 0 || remainingPortions > FoodBowl.MAX_PORTIONS) {
            throw new IllegalArgumentException("Invalid remaining portions: " + remainingPortions);
        }
    }
}
