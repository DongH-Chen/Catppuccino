package dev.cdh.constants;

public enum State {
    DEFAULT,
    WANDER,
    /** Walking towards a filled bowl because the kitten is hungry. */
    SEEKING_FOOD,
    /** Sitting at the bowl and eating one portion. */
    EATING
}
