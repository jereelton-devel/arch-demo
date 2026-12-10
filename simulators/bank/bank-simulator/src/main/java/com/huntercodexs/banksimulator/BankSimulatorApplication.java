package com.huntercodexs.banksimulator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Simulated bank of the customer (spec 042): a system apart from the CineGate platform, like the bank app the
 * customer already has. It pays the PIX of the cinema and tells the cinema; it never talks to the platform.
 */
@SpringBootApplication
@EnableScheduling
public class BankSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankSimulatorApplication.class, args);
    }
}
