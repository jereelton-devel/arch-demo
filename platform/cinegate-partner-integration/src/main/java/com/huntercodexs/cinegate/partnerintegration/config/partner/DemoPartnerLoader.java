package com.huntercodexs.cinegate.partnerintegration.config.partner;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Demo partner (served by CINEGATE-PARTNER-SIMULATOR): registered on startup when there is no partner.
 */
@Slf4j
@Component
public class DemoPartnerLoader implements ApplicationRunner {

    static final String DEMO_CODE = "CINE-DEMO";

    @Autowired
    PartnerRepository repository;

    @Value("${partner.demo.base-url}")
    String demoBaseUrl;

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        repository.save(PartnerEntity.register(DEMO_CODE, "Cine Demo", BaseUrl.of(demoBaseUrl), ConnectorType.SIMULATOR));
        log.info("Demo partner " + DEMO_CODE + " registered (" + demoBaseUrl + ")");
    }
}
