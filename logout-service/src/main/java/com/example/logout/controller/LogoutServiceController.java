package com.example.logout.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/logout")
public class LogoutController {

    @PostMapping("/do")
    public ResponseEntity<?> doLogout() throws InterruptedException {
        Thread.sleep(30);
        return ResponseEntity.ok("ok");
    }
}
