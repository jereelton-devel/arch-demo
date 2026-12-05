package com.huntercodexs.cinegate.router;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.netflix.zuul.EnableZuulProxy;
import org.springframework.stereotype.Controller;

@SpringBootApplication
@Controller
@EnableZuulProxy
@EnableDiscoveryClient
public class CinegateRouterApplication {

	public static void main(String[] args) {
		SpringApplication.run(CinegateRouterApplication.class, args);
	}

}
