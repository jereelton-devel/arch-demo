package com.huntercodexs.archdemo.partnerintegration.config.archdemo;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

/**
 * Service status checked by SERVICE-ROUTER before forwarding any request: the router calls
 * {requested path}/arch-demo-status (basic auth = eureka.security.login). The generic mapping covers every
 * endpoint of the service, including paths with ids (resource ids are constrained to digits).
 */
@Hidden
@RestController
@RequestMapping("${api.prefix}")
public class AliveController {

    @Autowired
    AliveService aliveService;

    @GetMapping(path = "/**/arch-demo-status")
    public String alive(HttpServletRequest request) {
        return aliveService.alive(request);
    }

}
