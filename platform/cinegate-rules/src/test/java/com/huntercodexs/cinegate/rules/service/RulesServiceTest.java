package com.huntercodexs.cinegate.rules.service;

import com.huntercodexs.cinegate.rules.database.model.RulesEntity;
import com.huntercodexs.cinegate.rules.database.model.RulesSettingsEntity;
import com.huntercodexs.cinegate.rules.database.repository.RulesRepository;
import com.huntercodexs.cinegate.rules.database.repository.RulesSettingsRepository;
import com.huntercodexs.cinegate.rules.dto.RulesRequestDto;
import com.huntercodexs.cinegate.rules.dto.RulesResponseDto;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyZeroInteractions;
import static org.mockito.Mockito.when;

public class RulesServiceTest {

    private RulesService service;
    private RulesRepository rulesRepository;
    private RulesSettingsRepository rulesSettingsRepository;

    @Before
    public void setUp() {
        rulesRepository = mock(RulesRepository.class);
        rulesSettingsRepository = mock(RulesSettingsRepository.class);
        service = new RulesService();
        service.rulesRepository = rulesRepository;
        service.rulesSettingsRepository = rulesSettingsRepository;
    }

    private static RulesRequestDto request(String serviceId, String code) {
        RulesRequestDto dto = new RulesRequestDto();
        dto.setServiceId(serviceId);
        dto.setRulesCode(code);
        return dto;
    }

    @Test
    public void activeRules() {
        when(rulesRepository.findByServiceIdAndRulesCode("CINEGATE-POSTAL-CODE", "XYZ12345"))
                .thenReturn(new RulesEntity(1L, "CINEGATE-POSTAL-CODE", "XYZ12345", 1, null, null));
        when(rulesSettingsRepository.findByRulesId(1L))
                .thenReturn(new RulesSettingsEntity(1L, 1L, 1, 1, "RULE-POSTAL-CODE-1", null, null, null));

        RulesResponseDto response = service.checkRules(request("CINEGATE-POSTAL-CODE", "XYZ12345"));

        assertTrue(response.getStatus());
    }

    @Test
    public void inactiveSettings() {
        when(rulesRepository.findByServiceIdAndRulesCode("CINEGATE-POSTAL-CODE", "XYZ12345"))
                .thenReturn(new RulesEntity(1L, "CINEGATE-POSTAL-CODE", "XYZ12345", 1, null, null));
        when(rulesSettingsRepository.findByRulesId(1L))
                .thenReturn(new RulesSettingsEntity(1L, 1L, 0, 1, "RULE-POSTAL-CODE-1", null, null, null));

        assertFalse(service.checkRules(request("CINEGATE-POSTAL-CODE", "XYZ12345")).getStatus());
    }

    /*spec 002, B7: a missing rule is "Rules NOK", not a NullPointerException answered as "Rules Exception: null"*/
    @Test
    public void unknownRules() {
        RulesResponseDto response = service.checkRules(request("CINEGATE-POSTAL-CODE", "WRONG"));
        assertFalse(response.getStatus());
        assertEquals("Rules NOK", response.getMessage());
        verifyZeroInteractions(rulesSettingsRepository);
    }

    @Test
    public void missingSettingsIsRulesNok() {
        when(rulesRepository.findByServiceIdAndRulesCode("CINEGATE-POSTAL-CODE", "XYZ12345"))
                .thenReturn(new RulesEntity(1L, "CINEGATE-POSTAL-CODE", "XYZ12345", 1, null, null));
        RulesResponseDto response = service.checkRules(request("CINEGATE-POSTAL-CODE", "XYZ12345"));
        assertFalse(response.getStatus());
        assertEquals("Rules NOK", response.getMessage());
    }

    @Test
    public void unexpectedErrorDoesNotExposeItsMessage() {
        when(rulesRepository.findByServiceIdAndRulesCode("CINEGATE-POSTAL-CODE", "XYZ12345"))
                .thenThrow(new IllegalStateException("could not execute query: jdbc:mysql://db/cinegate_rules"));
        RulesResponseDto response = service.checkRules(request("CINEGATE-POSTAL-CODE", "XYZ12345"));
        assertFalse(response.getStatus());
        assertEquals("Rules Exception", response.getMessage());
    }
}
