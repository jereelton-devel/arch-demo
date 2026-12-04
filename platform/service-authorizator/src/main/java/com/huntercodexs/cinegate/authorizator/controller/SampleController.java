package com.huntercodexs.cinegate.authorizator.controller;

import com.huntercodexs.cinegate.authorizator.config.cinegate.AliveService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

@RestController
@CrossOrigin(origins = "*")
public class SampleController {

    @Autowired
    AliveService aliveService;

    @GetMapping(path = "/huntercodexs/cinegate/service-authorizator/api/test")
    @ResponseBody
    public ResponseEntity<?> admin(HttpServletRequest headers) {
        return ResponseEntity.ok().body("Test is running on SERVICE-AUTHORIZATOR from CineGate");
    }

    /*Service status checked by SERVICE-ROUTER before forwarding requests to /api/test*/
    @GetMapping(path = "/huntercodexs/cinegate/service-authorizator/api/test/cinegate-status")
    @ResponseBody
    public String testStatus(HttpServletRequest request) {
        return aliveService.alive(request);
    }

}
