package com.huntercodexs.cinegate.partnersimulator.config.tenant;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Cinemas served by this simulator (spec 036). The main one comes from the original properties (partner.code,
 * partner.name, partner.api-key, partner.platform.*); others from partner.extra-tenants[n].*. Each one has its own
 * showtimes (and so reservations and charges), faults and event credentials.
 */
@Component
public class Tenants {

    private final Tenant main;
    private final List<Tenant> all;

    @Autowired
    public Tenants(Environment environment,
                   @Value("${partner.code:CINE-DEMO}") String code,
                   @Value("${partner.name:Cine Demo}") String name,
                   @Value("${partner.api-key}") String apiKey,
                   @Value("${partner.platform.client-id:}") String clientId,
                   @Value("${partner.platform.client-secret:}") String clientSecret,
                   @Value("${partner.platform.access-code:}") String accessCode,
                   @Value("${partner.platform.webhook-secret:}") String webhookSecret,
                   @Value("${partner.district:}") String district,
                   @Value("${partner.city:}") String city,
                   @Value("${partner.state:}") String state) {
        this(located(new Tenant(code, name, apiKey, clientId, clientSecret, accessCode, webhookSecret),
                        district, city, state),
                Binder.get(environment).bind("partner.extra-tenants", Bindable.listOf(Tenant.class))
                        .orElse(Collections.emptyList()));
    }

    private static Tenant located(Tenant tenant, String district, String city, String state) {
        tenant.setDistrict(district.isEmpty() ? null : district);
        tenant.setCity(city.isEmpty() ? null : city);
        tenant.setState(state.isEmpty() ? null : state);
        return tenant;
    }

    public Tenants(Tenant main, List<Tenant> extra) {
        this.main = main;
        List<Tenant> list = new ArrayList<>();
        list.add(main);
        list.addAll(extra);
        this.all = Collections.unmodifiableList(list);
    }

    public Tenant main() {
        return main;
    }

    public List<Tenant> all() {
        return all;
    }

    public Optional<Tenant> byCode(String code) {
        return all.stream().filter(tenant -> tenant.getCode().equals(code)).findFirst();
    }

    /** The tenant of the code, or the main one (records created before spec 036 belong to it). */
    public Tenant byCodeOrMain(String code) {
        return byCode(code).orElse(main);
    }

    /** The tenant of an X-Api-Key (constant-time comparison). */
    public Optional<Tenant> byApiKey(String received) {
        if (received == null) {
            return Optional.empty();
        }
        byte[] bytes = received.getBytes(StandardCharsets.UTF_8);
        Tenant found = null;
        for (Tenant tenant : all) {
            if (MessageDigest.isEqual(tenant.getApiKey().getBytes(StandardCharsets.UTF_8), bytes)) {
                found = tenant;
            }
        }
        return Optional.ofNullable(found);
    }

    /** Code for a record created now: the request tenant, or the main one (jobs, startup). */
    public String currentCode() {
        String code = TenantContext.code();
        return code == null ? main.getCode() : code;
    }
}
