package com.cricklocal.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CurrentAuditorContextTest {

    @Test
    void storesAndClearsCurrentUserId() {
        CurrentAuditorContext context = new CurrentAuditorContext();

        assertTrue(context.getCurrentUserId().isEmpty());

        context.setCurrentUserId(42L);
        assertEquals(42L, context.getCurrentUserId().orElseThrow());

        context.clear();
        assertTrue(context.getCurrentUserId().isEmpty());
    }

    @Test
    void nullUserIdClearsTheContext() {
        CurrentAuditorContext context = new CurrentAuditorContext();

        context.setCurrentUserId(42L);
        context.setCurrentUserId(null);

        assertTrue(context.getCurrentUserId().isEmpty());
    }
}
