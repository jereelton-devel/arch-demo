package com.huntercodexs.archdemo.partnersimulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PartnerSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PartnerSimulatorApplication.class, args);
    }
}
