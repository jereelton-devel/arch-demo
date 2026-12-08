package com.huntercodexs.cinegate.partnersimulator.config.tenant;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A cinema served by this simulator (spec 036): its X-Api-Key and the credentials it uses to send events to the
 * platform (partner OAuth2 client, partner Access-Code and webhook secret), and where it is (district, city, state:
 * shown in the back-office so the key in use is clear; the same address registered for the partner in the platform).
 * Secrets never appear in toString.
 */
@Getter
@Setter
@NoArgsConstructor
public class Tenant {

    private String code;
    private String name;
    private String apiKey;
    private String clientId;
    private String clientSecret;
    private String accessCode;
    private String webhookSecret;
    private String district;
    private String city;
    private String state;

    public Tenant(String code, String name, String apiKey, String clientId, String clientSecret, String accessCode,
                  String webhookSecret) {
        this.code = code;
        this.name = name;
        this.apiKey = apiKey;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.accessCode = accessCode;
        this.webhookSecret = webhookSecret;
    }

    @Override
    public String toString() {
        return "Tenant[" + code + "]";
    }
}
