package com.huntercodexs.archdemo.authorizator.controller;

import com.huntercodexs.archdemo.authorizator.config.archdemo.AliveService;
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

    @GetMapping(path = "/huntercodexs/arch-demo/service-authorizator/api/test")
    @ResponseBody
    public ResponseEntity<?> admin(HttpServletRequest headers) {
        return ResponseEntity.ok().body("Test is running on SERVICE-AUTHORIZATOR from ARCH-DEMO");
    }

    /*Service status checked by SERVICE-ROUTER before forwarding requests to /api/test*/
    @GetMapping(path = "/huntercodexs/arch-demo/service-authorizator/api/test/arch-demo-status")
    @ResponseBody
    public String testStatus(HttpServletRequest request) {
        return aliveService.alive(request);
    }

}
