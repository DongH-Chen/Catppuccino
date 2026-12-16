package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventRegistryTest {

    @Test
    void firesMatchingRulesInPriorityOrder() {
        EventRegistry<StringBuilder> registry = new EventRegistry<>();
        registry.register(new EventRule<>(CatEventType.CLICK, "low", 1,
                _ -> true, context -> context.append("low,")));
        registry.register(new EventRule<>(CatEventType.CLICK, "high", 10,
                _ -> true, context -> context.append("high,")));
        registry.register(new EventRule<>(CatEventType.CLICK, "guarded", 20,
                _ -> false, context -> context.append("guarded,")));

        StringBuilder log = new StringBuilder();
        assertTrue(registry.fire(CatEventType.CLICK, log));
        assertEquals("high,low,", log.toString());
    }

    @Test
    void fireReturnsFalseWhenNoRuleMatches() {
        EventRegistry<StringBuilder> registry = new EventRegistry<>();
        registry.register(EventRule.of(CatEventType.CLICK, "never",
                _ -> false, context -> context.append("ran,")));

        StringBuilder log = new StringBuilder();
        assertFalse(registry.fire(CatEventType.CLICK, log));
        assertFalse(registry.fire(CatEventType.DRAG, log));
        assertEquals("", log.toString());
    }

    @Test
    void defaultCatRegistryHasRulesForEveryEventType() {
        EventRegistry<Cat> registry = CatEvents.defaultRegistry();
        for (CatEventType type : CatEventType.values()) {
            assertFalse(registry.rules(type).isEmpty(), "no rules registered for " + type);
        }
        assertEquals(
                List.of("wander-move", "vertical-settle", "direction-tracking"),
                registry.rules(CatEventType.TICK).stream().map(EventRule::name).toList());
    }
}
