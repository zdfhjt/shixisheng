package com.example.shixiseng.controller;

import com.example.shixiseng.entity.Internship;
import com.example.shixiseng.service.DataAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class AnalysisController {

    private final DataAnalysisService analysisService;

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview() {
        return ResponseEntity.ok(analysisService.getOverviewStats());
    }

    @GetMapping("/city-distribution")
    public ResponseEntity<Map<String, Object>> getCityDistribution() {
        return ResponseEntity.ok(analysisService.getCityDistribution());
    }

    @GetMapping("/category-distribution")
    public ResponseEntity<Map<String, Object>> getCategoryDistribution() {
        return ResponseEntity.ok(analysisService.getCategoryDistribution());
    }

    @GetMapping("/salary")
    public ResponseEntity<Map<String, Object>> getSalaryAnalysis() {
        return ResponseEntity.ok(analysisService.getSalaryAnalysis());
    }

    @GetMapping("/company-scale")
    public ResponseEntity<Map<String, Object>> getCompanyScaleAnalysis() {
        return ResponseEntity.ok(analysisService.getCompanyScaleAnalysis());
    }

    @GetMapping("/industry")
    public ResponseEntity<Map<String, Object>> getIndustryAnalysis() {
        return ResponseEntity.ok(analysisService.getIndustryAnalysis());
    }

    @GetMapping("/hot-tags")
    public ResponseEntity<Map<String, Object>> getHotTagsAnalysis() {
        return ResponseEntity.ok(analysisService.getHotTagsAnalysis());
    }

    @GetMapping("/work-days")
    public ResponseEntity<Map<String, Object>> getWorkDaysAnalysis() {
        return ResponseEntity.ok(analysisService.getWorkDaysAnalysis());
    }

    @GetMapping("/internship-months")
    public ResponseEntity<Map<String, Object>> getInternshipMonthsAnalysis() {
        return ResponseEntity.ok(analysisService.getInternshipMonthsAnalysis());
    }

    @GetMapping("/search")
    public ResponseEntity<Page<Internship>> searchInternships(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(analysisService.searchInternships(keyword, city, category, pageable));
    }
}
