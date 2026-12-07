package com.huntercodexs.cinegate.partnerintegration.config.partner;

import com.huntercodexs.cinegate.partnerintegration.database.model.PartnerEntity;
import com.huntercodexs.cinegate.partnerintegration.database.repository.PartnerRepository;
import com.huntercodexs.cinegate.partnerintegration.domain.BaseUrl;
import com.huntercodexs.cinegate.partnerintegration.domain.CinemaAddress;
import com.huntercodexs.cinegate.partnerintegration.domain.ConnectorType;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Demo partners (all served by CINEGATE-PARTNER-SIMULATOR, one cinema each, spec 036): partner.demo.cinemas[n].*
 * Registered on startup when missing (by code); a demo partner without address receives the configured one.
 */
@Slf4j
@Component
public class DemoPartnerLoader implements ApplicationRunner {

    static final String DEMO_CODE = "CINE-DEMO";

    @Autowired
    PartnerRepository repository;

    @Autowired
    Environment environment;

    @Value("${partner.demo.base-url}")
    String demoBaseUrl;

    @Override
    public void run(ApplicationArguments args) {
        for (DemoCinema cinema : cinemas()) {
            Optional<PartnerEntity> existing = repository.findByCode(cinema.getCode());
            if (existing.isPresent() && existing.get().getAddress() != null) {
                continue;
            }
            PartnerEntity partner = existing.orElseGet(() -> PartnerEntity.register(cinema.getCode(), cinema.getName(),
                    BaseUrl.of(demoBaseUrl), ConnectorType.SIMULATOR));
            repository.save(partner.locatedAt(cinema.address()));
            log.info("Demo partner " + cinema.getCode() + (existing.isPresent() ? " located at " : " registered at ")
                    + cinema.getCity() + "/" + cinema.getState() + " (" + demoBaseUrl + ")");
        }
    }

    List<DemoCinema> cinemas() {
        return Binder.get(environment).bind("partner.demo.cinemas", Bindable.listOf(DemoCinema.class))
                .orElse(Collections.emptyList());
    }

    /** One demo cinema of the configuration. */
    @Getter
    @Setter
    public static class DemoCinema {
        private String code;
        private String name;
        private String postalCode;
        private String street;
        private String number;
        private String district;
        private String city;
        private String state;

        CinemaAddress address() {
            return new CinemaAddress(postalCode, street, number, district, city, state);
        }
    }
}
