package com.huntercodexs.cinegate.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

@SpringBootApplication
@EnableEurekaServer
public class CinegateDiscoveryApplication {

	public static void main(String[] args) {
		SpringApplication.run(CinegateDiscoveryApplication.class, args);
	}

}
