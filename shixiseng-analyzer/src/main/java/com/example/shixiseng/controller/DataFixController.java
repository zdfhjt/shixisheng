package com.example.shixiseng.controller;

import com.example.shixiseng.service.DataFixService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/fix")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DataFixController {

    private final DataFixService dataFixService;

    @PostMapping("/all")
    public ResponseEntity<Map<String, Object>> fixAllData() {
        dataFixService.fixAllData();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "数据修复完成");
        response.put("success", true);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/internships")
    public ResponseEntity<Map<String, Object>> fixInternships() {
        dataFixService.fixAllInternships();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "职位数据修复完成");
        response.put("success", true);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/companies")
    public ResponseEntity<Map<String, Object>> generateCompanies() {
        dataFixService.generateCompaniesFromInternships();
        Map<String, Object> response = new HashMap<>();
        response.put("message", "公司数据生成完成");
        response.put("success", true);
        return ResponseEntity.ok(response);
    }
}
