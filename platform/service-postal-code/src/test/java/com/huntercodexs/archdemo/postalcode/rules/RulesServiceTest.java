package com.huntercodexs.archdemo.postalcode.rules;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class RulesServiceTest {

    @Test
    public void forwardsTheReceivedAccessCode() {
        assertEquals("SYS-INTERNAL", RulesService.accessCodeOf("SYS-INTERNAL", "XYZ-123"));
    }

    @Test
    public void fallsBackToTheConfiguredAccessCode() {
        assertEquals("XYZ-123", RulesService.accessCodeOf(null, "XYZ-123"));
        assertEquals("XYZ-123", RulesService.accessCodeOf(" ", "XYZ-123"));
    }
}
