package dev.cdh.affiliate;

/**
 * Published asynchronously when a one-minute meal has been completed and its portion consumed.
 *
 * @param satiety hidden fullness after the meal
 * @param remainingPortions portions left in the bowl after the meal
 */
public record MealFinishedEvent(int satiety, int remainingPortions) {
    public MealFinishedEvent {
        if (satiety < 0 || satiety > Satiety.MAX) {
            throw new IllegalArgumentException("Invalid satiety: " + satiety);
        }
        if (remainingPortions < 0 || remainingPortions > FoodBowl.MAX_PORTIONS) {
            throw new IllegalArgumentException("Invalid remaining portions: " + remainingPortions);
        }
    }
}
