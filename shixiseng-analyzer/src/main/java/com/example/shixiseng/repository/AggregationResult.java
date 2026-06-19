package com.example.shixiseng.repository;

import lombok.Data;

@Data
public class AggregationResult {
    private String id;
    private Integer count;
    private Double avgMin;
    private Double avgMax;
    private Double avg;
    private Integer min;
    private Integer max;
}
