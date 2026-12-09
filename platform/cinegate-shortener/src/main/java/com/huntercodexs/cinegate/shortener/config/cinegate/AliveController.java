package com.huntercodexs.cinegate.shortener.config.cinegate;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

/**
 * Service status checked by CINEGATE-ROUTER before forwarding any request: the router calls
 * {requested path}/cinegate-status (basic auth = eureka.security.login). The generic mapping covers every
 * endpoint of the service, including paths with ids (the short link itself, /s/{code}, is outside the prefix and has no status check).
 */
@Hidden
@RestController
@RequestMapping("${api.prefix}")
public class AliveController {

    @Autowired
    AliveService aliveService;

    @GetMapping(path = "/**/cinegate-status")
    public String alive(HttpServletRequest request) {
        return aliveService.alive(request);
    }

}
