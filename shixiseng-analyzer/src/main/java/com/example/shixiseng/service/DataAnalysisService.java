package com.example.shixiseng.service;

import com.example.shixiseng.entity.Internship;
import com.example.shixiseng.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.BucketOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataAnalysisService {

    private final InternshipRepository internshipRepository;
    private final CompanyRepository companyRepository;
    private final MongoTemplate mongoTemplate;

    // 城市分布统计（已有聚合，保持不变）
    public Map<String, Object> getCityDistribution() {
        List<AggregationResult> stats = internshipRepository.countByCity();
        List<String> cities = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        for (AggregationResult stat : stats) {
            if (stat.getId() != null) {
                cities.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("cities", cities);
        result.put("counts", counts);
        return result;
    }

    // 职位分类统计（已有聚合，保持不变）
    public Map<String, Object> getCategoryDistribution() {
        List<AggregationResult> stats = internshipRepository.countByCategory();
        List<String> categories = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        for (AggregationResult stat : stats) {
            if (stat.getId() != null) {
                categories.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("categories", categories);
        result.put("counts", counts);
        return result;
    }

    // 薪资分析 - 使用 MongoDB 聚合替代 findAll()
    public Map<String, Object> getSalaryAnalysis() {
        // 按城市平均薪资（服务端聚合）
        List<AggregationResult> cityStats = internshipRepository.avgSalaryByCity();
        Map<String, Double> cityAvgSalary = new LinkedHashMap<>();
        for (AggregationResult stat : cityStats) {
            if (stat.getId() != null && stat.getAvg() != null) {
                cityAvgSalary.put(stat.getId(), Math.round(stat.getAvg() * 100.0) / 100.0);
            }
        }

        // 薪资区间分布（MongoTemplate $bucket）
        Map<String, Integer> salaryRanges = getSalaryRangeDistribution();

        // 薪资统计（min/max/avg 服务端聚合 + 中位数投影计算）
        AggregationResult salaryStatsResult = internshipRepository.calculateSalaryStats();
        Map<String, Object> salaryStats = new HashMap<>();
        if (salaryStatsResult != null && salaryStatsResult.getAvg() != null) {
            salaryStats.put("maxSalary", salaryStatsResult.getMax() != null ? salaryStatsResult.getMax().intValue() : 0);
            salaryStats.put("minSalary", salaryStatsResult.getMin() != null ? salaryStatsResult.getMin().intValue() : 0);
            salaryStats.put("avgSalary", Math.round(salaryStatsResult.getAvg()));

            // 中位数：只投影片段字段，不加载完整文档
            List<AggregationResult> sorted = internshipRepository.sortedSalaries();
            List<Double> salaries = sorted.stream()
                    .map(AggregationResult::getAvg)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            if (!salaries.isEmpty()) {
                int mid = salaries.size() / 2;
                double median = salaries.size() % 2 == 1
                        ? salaries.get(mid)
                        : (salaries.get(mid - 1) + salaries.get(mid)) / 2.0;
                salaryStats.put("medianSalary", Math.round(median));
            } else {
                salaryStats.put("medianSalary", 0);
            }
        } else {
            salaryStats.put("maxSalary", 0);
            salaryStats.put("minSalary", 0);
            salaryStats.put("avgSalary", 0);
            salaryStats.put("medianSalary", 0);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("cityAvgSalary", cityAvgSalary);
        result.put("salaryRanges", salaryRanges);
        result.put("salaryStats", salaryStats);
        return result;
    }

    private Map<String, Integer> getSalaryRangeDistribution() {
        BucketOperation bucket = Aggregation.bucket("avgSalary")
                .withBoundaries(0, 100, 150, 200, 300, 10000)
                .withDefaultBucket("other")
                .andOutputCount().as("count");

        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("salaryMin").ne(null)),
                Aggregation.project().and(
                        org.springframework.data.mongodb.core.aggregation.ArithmeticOperators.valueOf("salaryMin")
                                .add(org.springframework.data.mongodb.core.aggregation.ArithmeticOperators.valueOf("salaryMax")
                                        .divideBy(2))
                ).as("avgSalary"),
                bucket
        );

        AggregationResults<Map> results = mongoTemplate.aggregate(agg, "internships", Map.class);
        List<Map> mappedResults = results.getMappedResults();

        Map<Integer, String> boundaryLabels = new LinkedHashMap<>();
        boundaryLabels.put(0, "100以下");
        boundaryLabels.put(100, "100-150");
        boundaryLabels.put(150, "150-200");
        boundaryLabels.put(200, "200-300");
        boundaryLabels.put(300, "300以上");

        Map<String, Integer> salaryRanges = new LinkedHashMap<>();
        salaryRanges.put("100以下", 0);
        salaryRanges.put("100-150", 0);
        salaryRanges.put("150-200", 0);
        salaryRanges.put("200-300", 0);
        salaryRanges.put("300以上", 0);

        for (Map row : mappedResults) {
            Object idObj = row.get("_id");
            if (idObj instanceof Number) {
                int boundary = ((Number) idObj).intValue();
                int count = row.get("count") instanceof Number ? ((Number) row.get("count")).intValue() : 0;
                String label = boundaryLabels.get(boundary);
                if (label != null) {
                    salaryRanges.put(label, count);
                }
            }
        }
        return salaryRanges;
    }

    // 公司规模分析（已有聚合，保持不变）
    public Map<String, Object> getCompanyScaleAnalysis() {
        List<AggregationResult> stats = companyRepository.countByScale();
        List<String> scales = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        for (AggregationResult stat : stats) {
            if (stat.getId() != null) {
                scales.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("scales", scales);
        result.put("counts", counts);
        return result;
    }

    // 行业分布分析（已有聚合，保持不变）
    public Map<String, Object> getIndustryAnalysis() {
        List<AggregationResult> stats = companyRepository.countByIndustry();
        List<String> industries = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();

        for (AggregationResult stat : stats) {
            if (stat.getId() != null) {
                industries.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("industries", industries);
        result.put("counts", counts);
        return result;
    }

    // 热门标签分析 - 使用 MongoDB $unwind + $group 聚合
    public Map<String, Object> getHotTagsAnalysis() {
        List<AggregationResult> stats = internshipRepository.countByTag();

        List<String> tags = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (AggregationResult stat : stats) {
            if (stat.getId() != null) {
                tags.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("tags", tags);
        result.put("counts", counts);
        return result;
    }

    // 工作天数分析 - 使用 MongoDB 聚合
    public Map<String, Object> getWorkDaysAnalysis() {
        List<NumericAggregationResult> stats = internshipRepository.countByWorkDays();

        List<Integer> days = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (NumericAggregationResult stat : stats) {
            if (stat.getId() != null) {
                days.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("days", days);
        result.put("counts", counts);
        return result;
    }

    // 实习时长分析 - 使用 MongoDB 聚合
    public Map<String, Object> getInternshipMonthsAnalysis() {
        List<NumericAggregationResult> stats = internshipRepository.countByInternshipMonths();

        List<Integer> months = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (NumericAggregationResult stat : stats) {
            if (stat.getId() != null) {
                months.add(stat.getId());
                counts.add(stat.getCount());
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("months", months);
        result.put("counts", counts);
        return result;
    }

    // 综合统计 - 使用 MongoDB 聚合计算平均薪资
    public Map<String, Object> getOverviewStats() {
        long totalJobs = internshipRepository.count();
        long totalCompanies = companyRepository.count();

        // 使用聚合计算平均薪资，替代 findAll()
        AggregationResult avgResult = internshipRepository.averageSalaryOverall();
        double avgSalary = (avgResult != null && avgResult.getAvg() != null) ? avgResult.getAvg() : 0;

        // 热门城市（已有聚合）
        List<String> hotCities = internshipRepository.countByCity()
                .stream()
                .limit(5)
                .map(AggregationResult::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("totalJobs", totalJobs);
        result.put("totalCompanies", totalCompanies);
        result.put("avgSalary", Math.round(avgSalary * 100.0) / 100.0);
        result.put("hotCities", hotCities);
        return result;
    }

    // 搜索职位 - 使用 MongoTemplate 动态查询 + 服务端分页
    public Page<Internship> searchInternships(String keyword, String city, String category, Pageable pageable) {
        Query query = new Query();

        if (keyword != null && !keyword.isEmpty()) {
            query.addCriteria(TextCriteria.forDefaultLanguage().matching(keyword));
        }
        if (city != null && !city.isEmpty()) {
            query.addCriteria(Criteria.where("city").is(city));
        }
        if (category != null && !category.isEmpty()) {
            query.addCriteria(Criteria.where("category").is(category));
        }

        long total = mongoTemplate.count(query, Internship.class);
        query.with(pageable);
        List<Internship> content = mongoTemplate.find(query, Internship.class);

        return new PageImpl<>(content, pageable, total);
    }
}
