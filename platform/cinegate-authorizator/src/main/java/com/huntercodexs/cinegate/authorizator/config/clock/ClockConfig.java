package com.huntercodexs.cinegate.authorizator.config.clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    /*UTC clock, replaced by a fixed clock in the tests*/
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
