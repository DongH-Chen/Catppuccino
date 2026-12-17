package dev.cdh.affiliate;

/**
 * Published asynchronously after a click adds one portion of kibble to the bowl.
 *
 * @param portions number of portions in the bowl after the click
 */
public record FoodAddedEvent(int portions) {
    public FoodAddedEvent {
        if (portions < 1 || portions > FoodBowl.MAX_PORTIONS) {
            throw new IllegalArgumentException("Food portions must be between 1 and " + FoodBowl.MAX_PORTIONS + ": " + portions);
        }
    }
}
