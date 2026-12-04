package com.huntercodexs.cinegate.useraddresses;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class UserAddressesApplication {

	public static void main(String[] args) {
		SpringApplication.run(UserAddressesApplication.class, args);
	}

}
