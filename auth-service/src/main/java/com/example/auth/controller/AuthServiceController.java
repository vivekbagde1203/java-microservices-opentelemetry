package com.example.auth.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private RestTemplate restTemplate;

    @PostMapping("/login")
    public ResponseEntity<?> login() {
        Map<String,String> body = new HashMap<>();
        body.put("msg","user-logged-in");
        try {
            restTemplate.postForEntity("http://data-service.dev.svc.cluster.local:8082/data/insert", body, String.class);
        } catch (Exception e) { }
        return ResponseEntity.ok("logged-in");
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        try {
            restTemplate.postForEntity("http://logout-service.dev.svc.cluster.local:8083/logout/do", null, String.class);
        } catch (Exception e) { }
        return ResponseEntity.ok("logged-out");
    }
}
