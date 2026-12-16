package dev.cdh.affiliate;

/**
 * Events fired into the cat's state machine. Rules are registered for a type by {@link CatEvents}; the cat loop and
 * user input only fire the events and never need to know what reacts to them.
 */
public enum CatEventType {
    /** Fired once per animation tick before movement is applied. */
    TICK,
    /** Fired when the current animation reaches the end of its last frame's delay. */
    ANIMATION_COMPLETE,
    /** Fired once per tick before bubble animation, so rules can choose which bubble an action shows. */
    BUBBLE_SYNC,
    CLICK,
    DRAG_START,
    DRAG,
    DRAG_END,
    /** Fired by the controller when the next wander attempt is due. */
    WANDER_TIMER
}
