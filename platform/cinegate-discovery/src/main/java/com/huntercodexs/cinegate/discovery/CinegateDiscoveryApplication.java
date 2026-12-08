package com.huntercodexs.cinegate.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

import de.codecentric.boot.admin.server.config.EnableAdminServer;

/*Eureka Server and Spring Boot Admin (spec 038, under /admin): the Admin finds the applications in this registry*/
@SpringBootApplication
@EnableEurekaServer
@EnableAdminServer
public class CinegateDiscoveryApplication {

	public static void main(String[] args) {
		SpringApplication.run(CinegateDiscoveryApplication.class, args);
	}

}
