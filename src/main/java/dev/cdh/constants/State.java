package dev.cdh.constants;

public enum State {
    DEFAULT,
    WANDER,
    /** Walking toward the mouse pointer while follow mode is enabled. */
    FOLLOWING,
    /** Walking towards a filled bowl because the kitten is hungry. */
    SEEKING_FOOD,
    /** Sitting at the bowl and eating one portion. */
    EATING
}
