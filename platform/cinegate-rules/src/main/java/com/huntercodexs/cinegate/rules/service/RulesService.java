package com.huntercodexs.cinegate.rules.service;

import com.huntercodexs.cinegate.rules.database.model.RulesEntity;
import com.huntercodexs.cinegate.rules.database.model.RulesSettingsEntity;
import com.huntercodexs.cinegate.rules.database.repository.RulesRepository;
import com.huntercodexs.cinegate.rules.database.repository.RulesSettingsRepository;
import com.huntercodexs.cinegate.rules.dto.RulesRequestDto;
import com.huntercodexs.cinegate.rules.dto.RulesResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RefreshScope
@Service
@Slf4j
public class RulesService {

    @Autowired
    RulesRepository rulesRepository;

    @Autowired
    RulesSettingsRepository rulesSettingsRepository;

    /**
     * The queries only return active rules/settings: a missing one means "not allowed" (Rules NOK). Spec 002, B7:
     * before, a missing rule raised a NullPointerException answered as "Rules Exception: null", and unexpected
     * errors exposed their internal message.
     */
    public RulesResponseDto checkRules(RulesRequestDto rulesRequestDto) {

        RulesResponseDto rulesResponseDto = new RulesResponseDto();
        rulesResponseDto.setStatus(false);
        rulesResponseDto.setMessage("Rules NOK");

        try {

            RulesEntity rules = rulesRepository.findByServiceIdAndRulesCode(rulesRequestDto.getServiceId(), rulesRequestDto.getRulesCode());
            if (rules == null || rules.getStatus() != 1) {
                log.warn("Rules not found or inactive: service [{}] code [{}]", rulesRequestDto.getServiceId(), rulesRequestDto.getRulesCode());
                return rulesResponseDto;
            }

            RulesSettingsEntity rulesSettings = rulesSettingsRepository.findByRulesId(rules.getId());
            if (rulesSettings == null || rulesSettings.getStatus() != 1) {
                log.warn("Rules settings not found or inactive: rules id [{}]", rules.getId());
                return rulesResponseDto;
            }

            rulesResponseDto.setStatus(true);
            rulesResponseDto.setMessage("Rules OK");

        } catch (RuntimeException re) {
            log.error("Rules check failed: " + re.getMessage());
            rulesResponseDto.setStatus(false);
            rulesResponseDto.setMessage("Rules Exception");
        }

        return rulesResponseDto;

    }
}
