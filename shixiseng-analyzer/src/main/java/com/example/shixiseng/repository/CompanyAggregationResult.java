package com.example.shixiseng.repository;

import lombok.Data;

@Data
public class CompanyAggregationResult {
    private String id;
    private Integer jobCount;
    private String firstIndustry;
    private String firstScale;
    private String firstStage;
    private String firstCity;
}
