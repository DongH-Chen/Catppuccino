package dev.cdh.affiliate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Registry that dispatches events to the rules registered for their {@link CatEventType}.
 *
 * <p>All matching rules run, in descending priority order, so registered actions stay independent of each other.
 * New behaviours are added by registering another {@link EventRule}; no dispatch code needs to change.
 */
public final class EventRegistry<C> {
    private final Map<CatEventType, List<EventRule<C>>> rules = new EnumMap<>(CatEventType.class);

    public void register(EventRule<C> rule) {
        List<EventRule<C>> listeners = rules.computeIfAbsent(rule.type(), _ -> new ArrayList<>());
        listeners.add(rule);
        listeners.sort(Comparator.comparingInt((EventRule<C> listener) -> listener.priority()).reversed());
    }

    /**
     * Runs every rule registered for {@code type} whose condition matches.
     *
     * @return whether at least one rule matched
     */
    public boolean fire(CatEventType type, C context) {
        List<EventRule<C>> listeners = rules.get(type);
        if (listeners == null) {
            return false;
        }
        boolean fired = false;
        for (EventRule<C> listener : listeners) {
            if (listener.condition().test(context)) {
                listener.action().accept(context);
                fired = true;
            }
        }
        return fired;
    }

    /**
     * Returns the rules registered for {@code type}, in dispatch order. Intended for inspection and tests.
     */
    public List<EventRule<C>> rules(CatEventType type) {
        return List.copyOf(rules.getOrDefault(type, List.of()));
    }
}
