package com.example.data.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/data")
public class DataController {

    @PostMapping("/insert")
    public ResponseEntity<?> insert(@RequestBody(required=false) Map<String,Object> payload) throws InterruptedException {
        Thread.sleep(50);
        return ResponseEntity.ok("inserted");
    }
}
