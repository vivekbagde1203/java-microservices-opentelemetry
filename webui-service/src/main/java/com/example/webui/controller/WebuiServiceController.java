package com.example.webui.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/webui")
public class WebUiController {

    @Autowired
    private RestTemplate restTemplate;

    @GetMapping("/login")
    public ResponseEntity<?> loginFlow() {
        try {
            restTemplate.postForEntity("http://auth-service.dev.svc.cluster.local:8081/auth/login", null, String.class);
        } catch (Exception e) { }
        Map<String,String> body = new HashMap<>();
        body.put("from","webui");
        try {
            restTemplate.postForEntity("http://data-service.dev.svc.cluster.local:8082/data/insert", body, String.class);
        } catch (Exception e) { }
        return ResponseEntity.ok("webui-login-done");
    }

    @GetMapping("/logout")
    public ResponseEntity<?> logoutFlow() {
        try {
            restTemplate.postForEntity("http://auth-service.dev.svc.cluster.local:8081/auth/logout", null, String.class);
        } catch (Exception e) { }
        return ResponseEntity.ok("webui-logout-done");
    }
}
