package dev.cdh.affiliate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoodBowlTest {

    @Test
    void startsEmptyAndAddsOnePortionPerClickUpToCapacity() {
        FoodBowl bowl = new FoodBowl();
        assertFalse(bowl.hasFood());

        assertTrue(bowl.addPortion());
        assertEquals(1, bowl.portions());
        assertTrue(bowl.addPortion());
        assertTrue(bowl.addPortion());
        assertEquals(FoodBowl.MAX_PORTIONS, bowl.portions());
        assertFalse(bowl.addPortion());
        assertEquals(FoodBowl.MAX_PORTIONS, bowl.portions());
    }

    @Test
    void catConsumesOnePortionAtATime() {
        FoodBowl bowl = new FoodBowl(2);

        assertTrue(bowl.consumePortion());
        assertEquals(1, bowl.portions());
        assertTrue(bowl.hasFood());
        assertTrue(bowl.consumePortion());
        assertFalse(bowl.hasFood());
        assertFalse(bowl.consumePortion());
    }

    @Test
    void rejectsOutOfRangeInitialPortions() {
        assertThrows(IllegalArgumentException.class, () -> new FoodBowl(-1));
        assertThrows(IllegalArgumentException.class, () -> new FoodBowl(FoodBowl.MAX_PORTIONS + 1));
    }
}
