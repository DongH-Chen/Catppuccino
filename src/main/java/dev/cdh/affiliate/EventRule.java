package dev.cdh.affiliate;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * One registered event rule. The rule reacts to {@code type} when its {@code condition} holds; {@code action} then
 * mutates the context. Rules with a higher {@code priority} run first.
 */
public record EventRule<C>(
        CatEventType type,
        String name,
        int priority,
        Predicate<C> condition,
        Consumer<C> action) {

    public EventRule {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(action, "action");
    }

    public static <C> EventRule<C> of(
            CatEventType type, String name, Predicate<C> condition, Consumer<C> action) {
        return new EventRule<>(type, name, 0, condition, action);
    }
}
