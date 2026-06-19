package com.example.shixiseng.controller;

import com.example.shixiseng.service.MockDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/mock")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MockDataController {

    private final MockDataService mockDataService;

    @PostMapping("/generate")
    public ResponseEntity<Map<String, Object>> generateMockData(
            @RequestParam(defaultValue = "100") int count) {
        mockDataService.generateMockData(count);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "成功生成 " + count + " 条模拟数据");
        response.put("success", true);
        return ResponseEntity.ok(response);
    }
}
