package com.huntercodexs.cinegate.authorizator.config.oauth2.schema;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Creates the JdbcTokenStore tables (oauth-schema.sql, idempotent) when the application is ready.
 * spring.datasource.initialization-mode is not used because it conflicts with the @RefreshScope
 * dataSource created by Spring Cloud (circular reference on Spring Boot 2.0).
 */
@Slf4j
@Component
public class OAuthSchemaInitializer {

    @Autowired
    DataSource dataSource;

    @EventListener(ApplicationReadyEvent.class)
    public void createTokenStoreTables() {
        new ResourceDatabasePopulator(new ClassPathResource("oauth-schema.sql")).execute(dataSource);
        log.info("OAuth2 token store tables checked (oauth-schema.sql)");
    }
}
