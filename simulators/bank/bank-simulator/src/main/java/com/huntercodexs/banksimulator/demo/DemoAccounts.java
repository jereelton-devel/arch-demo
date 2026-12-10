package com.huntercodexs.banksimulator.demo;

import com.huntercodexs.banksimulator.database.model.AccountEntity;
import com.huntercodexs.banksimulator.database.repository.AccountRepository;
import com.huntercodexs.banksimulator.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** Demo accounts of the simulated bank (spec 042), created on startup when missing. Demo values, no real money. */
@Slf4j
@Component
public class DemoAccounts implements ApplicationRunner {

    /*branch, account, holder*/
    static final List<String[]> ACCOUNTS = Arrays.asList(
            new String[]{"0001", "12345-6", "Maria Silva"},
            new String[]{"0001", "65432-1", "João Souza"});

    @Autowired
    AccountRepository accounts;

    @Autowired
    Clock clock;

    @Value("${bank.demo.accounts-enabled:true}")
    boolean enabled = true;

    @Value("${bank.demo.password:123456}")
    String password = "123456";

    @Value("${bank.demo.initial-balance:1000.00}")
    BigDecimal initialBalance = new BigDecimal("1000.00");

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        for (String[] demo : ACCOUNTS) {
            if (!accounts.findByBranchAndNumber(demo[0], demo[1]).isPresent()) {
                accounts.save(AccountEntity.open(demo[0], demo[1], demo[2], SessionService.PASSWORDS.encode(password),
                        initialBalance, LocalDateTime.now(clock).withNano(0)));
                log.info("Demo account " + demo[0] + "/" + demo[1] + " created");
            }
        }
    }
}
