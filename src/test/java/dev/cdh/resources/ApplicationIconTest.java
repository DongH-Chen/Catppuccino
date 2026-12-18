package dev.cdh.resources;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ApplicationIconTest {
    @Test
    void loadsTheBundledApplicationIcon() {
        BufferedImage icon = ApplicationIcon.load();

        assertNotNull(icon);
        assertEquals(100, icon.getWidth());
        assertEquals(100, icon.getHeight());
        assertNotNull(icon.getRaster().getDataBuffer());
    }
}
