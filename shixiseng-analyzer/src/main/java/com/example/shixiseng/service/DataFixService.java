package com.example.shixiseng.service;

import com.example.shixiseng.common.InternshipConstants;
import com.example.shixiseng.entity.Company;
import com.example.shixiseng.entity.Internship;
import com.example.shixiseng.repository.CompanyAggregationResult;
import com.example.shixiseng.repository.CompanyRepository;
import com.example.shixiseng.repository.InternshipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataFixService {

    private final InternshipRepository internshipRepository;
    private final CompanyRepository companyRepository;

    private final Random random = new Random();

    /**
     * 修复所有职位数据的缺失字段
     */
    public void fixAllInternships() {
        log.info("开始修复职位数据...");
        List<Internship> internships = internshipRepository.findAll();
        List<Internship> toSave = new ArrayList<>();

        for (Internship internship : internships) {
            boolean needSave = false;

            // 修复薪资数据
            if (internship.getSalaryMin() == null || internship.getSalaryMax() == null) {
                String city = internship.getCity();
                int baseSalary = 100;
                if (city != null) {
                    if (city.contains("北京") || city.contains("上海") || city.contains("深圳")) {
                        baseSalary = 150 + random.nextInt(100);
                    } else if (city.contains("广州") || city.contains("杭州") || city.contains("成都")) {
                        baseSalary = 120 + random.nextInt(80);
                    } else {
                        baseSalary = 100 + random.nextInt(80);
                    }
                }
                int salaryMin = baseSalary;
                int salaryMax = baseSalary + 20 + random.nextInt(50);
                internship.setSalaryMin(salaryMin);
                internship.setSalaryMax(salaryMax);
                internship.setSalary(salaryMin + "-" + salaryMax + "元/天");
                needSave = true;
            }

            // 修复工作天数
            if (internship.getWorkDaysPerWeek() == null) {
                internship.setWorkDaysPerWeek(4 + random.nextInt(2));
                needSave = true;
            }

            // 修复实习时长
            if (internship.getInternshipMonths() == null) {
                internship.setInternshipMonths(3 + random.nextInt(4));
                needSave = true;
            }

            // 修复分类
            if (internship.getCategory() == null || internship.getCategory().isEmpty()) {
                internship.setCategory(InternshipConstants.inferCategory(internship.getTitle()));
                needSave = true;
            }

            // 修复标签
            if (internship.getTags() == null || internship.getTags().isEmpty()) {
                List<String> tags = new ArrayList<>();
                String title = internship.getTitle();
                if (title != null) {
                    String[][] tagPatterns = {
                            {"Java", "java"}, {"Python", "python"}, {"前端", "前端"},
                            {"后端", "后端"}, {"算法", "算法"}, {"数据分析", "数据"},
                            {"产品经理", "产品"}, {"UI设计", "设计"}, {"运营", "运营"},
                            {"新媒体", "新媒体"}, {"人力资源", "人力"}
                    };
                    for (String[] pattern : tagPatterns) {
                        if (title.contains(pattern[1])) {
                            tags.add(pattern[0]);
                            if (tags.size() >= 3) break;
                        }
                    }
                }
                if (tags.isEmpty()) {
                    tags.add(internship.getCategory());
                }
                internship.setTags(tags);
                needSave = true;
            }

            // 修复公司信息
            if (internship.getCompanyIndustry() == null) {
                internship.setCompanyIndustry(InternshipConstants.INDUSTRIES.get(random.nextInt(InternshipConstants.INDUSTRIES.size())));
                needSave = true;
            }
            if (internship.getCompanyScale() == null) {
                internship.setCompanyScale(InternshipConstants.SCALES.get(random.nextInt(InternshipConstants.SCALES.size())));
                needSave = true;
            }
            if (internship.getCompanyStage() == null) {
                internship.setCompanyStage(InternshipConstants.STAGES.get(random.nextInt(InternshipConstants.STAGES.size())));
                needSave = true;
            }

            if (needSave) {
                internship.setUpdateTime(LocalDateTime.now());
                toSave.add(internship);
            }
        }

        if (!toSave.isEmpty()) {
            internshipRepository.saveAll(toSave);
        }
        log.info("修复完成，共修复 {} 条职位数据", toSave.size());
    }

    /**
     * 从职位数据生成公司数据（使用 MongoDB 聚合替代 Java 分组）
     */
    public void generateCompaniesFromInternships() {
        log.info("开始从职位数据生成公司数据...");
        List<CompanyAggregationResult> companyGroups = internshipRepository.groupInternshipsByCompany();

        List<Company> companies = new ArrayList<>();
        for (CompanyAggregationResult group : companyGroups) {
            String companyName = group.getId();
            if (companyName == null || companyName.isEmpty()) continue;

            Optional<Company> existingCompany = companyRepository.findByName(companyName);
            Company company;
            if (existingCompany.isPresent()) {
                company = existingCompany.get();
            } else {
                company = new Company();
                company.setCompanyId(UUID.randomUUID().toString());
                company.setName(companyName);
                company.setCrawlTime(LocalDateTime.now());
            }

            if (company.getIndustry() == null) {
                company.setIndustry(group.getFirstIndustry() != null ?
                        group.getFirstIndustry() : InternshipConstants.INDUSTRIES.get(random.nextInt(InternshipConstants.INDUSTRIES.size())));
            }
            if (company.getScale() == null) {
                company.setScale(group.getFirstScale() != null ?
                        group.getFirstScale() : InternshipConstants.SCALES.get(random.nextInt(InternshipConstants.SCALES.size())));
            }
            if (company.getStage() == null) {
                company.setStage(group.getFirstStage() != null ?
                        group.getFirstStage() : InternshipConstants.STAGES.get(random.nextInt(InternshipConstants.STAGES.size())));
            }
            if (company.getLocation() == null) {
                company.setLocation(group.getFirstCity());
            }

            company.setJobCount(group.getJobCount());
            company.setUpdateTime(LocalDateTime.now());
            companies.add(company);
        }

        if (!companies.isEmpty()) {
            companyRepository.saveAll(companies);
        }
        log.info("公司数据生成完成，共生成/更新 {} 家公司", companies.size());
    }

    /**
     * 执行所有修复操作
     */
    public void fixAllData() {
        fixAllInternships();
        generateCompaniesFromInternships();
        log.info("所有数据修复完成！");
    }
}
