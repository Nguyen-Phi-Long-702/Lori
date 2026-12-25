package com.example.lori.view;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputActionTest {

    @Test
    public void requiresBothTextAndAvailability() {
        assertFalse(InputAction.canSubmit(null, "a"));
        assertFalse(InputAction.canSubmit(false, "a"));
        assertFalse(InputAction.canSubmit(true, "   "));
        assertTrue(InputAction.canSubmit(true, " a "));
    }
}
