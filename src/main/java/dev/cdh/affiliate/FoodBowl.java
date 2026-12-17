package dev.cdh.affiliate;

/**
 * Model for the food bowl. A click adds one portion; the kitten consumes one portion per meal.
 */
public final class FoodBowl {
    public static final int MAX_PORTIONS = 3;

    private int portions;

    public FoodBowl() {
        this(0);
    }

    public FoodBowl(int portions) {
        if (portions < 0 || portions > MAX_PORTIONS) {
            throw new IllegalArgumentException("Food portions must be between 0 and " + MAX_PORTIONS + ": " + portions);
        }
        this.portions = portions;
    }

    /**
     * Adds one portion if there is room.
     *
     * @return whether food was added
     */
    public boolean addPortion() {
        if (portions >= MAX_PORTIONS) {
            return false;
        }
        portions++;
        return true;
    }

    /**
     * Gives one portion to the kitten if any is left.
     *
     * @return whether a portion was consumed
     */
    public boolean consumePortion() {
        if (portions <= 0) {
            return false;
        }
        portions--;
        return true;
    }

    public int portions() {
        return portions;
    }

    public boolean hasFood() {
        return portions > 0;
    }
}
