package com.example.shixiseng.service;

import com.example.shixiseng.common.InternshipConstants;
import com.example.shixiseng.entity.Company;
import com.example.shixiseng.entity.Internship;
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
public class MockDataService {

    private final InternshipRepository internshipRepository;
    private final CompanyRepository companyRepository;

    private final Random random = new Random();

    public void generateMockData(int count) {
        log.info("开始生成 {} 条模拟数据...", count);

        // 先清空旧数据
        internshipRepository.deleteAll();
        companyRepository.deleteAll();

        // 生成公司数据（批量保存）
        List<Company> companies = new ArrayList<>();
        for (String companyName : InternshipConstants.COMPANIES) {
            Company company = new Company();
            company.setCompanyId(UUID.randomUUID().toString());
            company.setName(companyName);
            company.setIndustry(InternshipConstants.INDUSTRIES.get(random.nextInt(InternshipConstants.INDUSTRIES.size())));
            company.setScale(random.nextInt(5) == 0 ? "1000-9999人" :
                    random.nextInt(3) == 0 ? "100-499人" : "500-999人");
            company.setStage(random.nextInt(3) == 0 ? "上市公司" :
                    random.nextInt(2) == 0 ? "C轮" : "D轮及以上");
            company.setLocation(InternshipConstants.CITIES.get(random.nextInt(InternshipConstants.CITIES.size())));
            company.setJobCount(random.nextInt(50) + 10);
            company.setCrawlTime(LocalDateTime.now());
            company.setUpdateTime(LocalDateTime.now());
            companies.add(company);
        }
        companyRepository.saveAll(companies);

        // 生成职位数据（批量保存）
        List<Internship> internships = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Internship internship = new Internship();
            internship.setJobId(UUID.randomUUID().toString());
            internship.setTitle(InternshipConstants.JOB_TITLES.get(random.nextInt(InternshipConstants.JOB_TITLES.size())));
            internship.setCompanyName(InternshipConstants.COMPANIES.get(random.nextInt(InternshipConstants.COMPANIES.size())));

            String city = InternshipConstants.CITIES.get(random.nextInt(InternshipConstants.CITIES.size()));
            internship.setCity(city);
            internship.setDistrict(city + "区");

            // 薪资 100-400元/天
            int salaryMin = (random.nextInt(20) + 10) * 10;
            int salaryMax = salaryMin + random.nextInt(20) * 10;
            internship.setSalary(salaryMin + "-" + salaryMax + "元/天");
            internship.setSalaryMin(salaryMin);
            internship.setSalaryMax(salaryMax);

            internship.setWorkDaysPerWeek(random.nextInt(3) + 3); // 3-5天
            internship.setInternshipMonths(random.nextInt(5) + 2); // 2-6个月

            String category = InternshipConstants.CATEGORIES.get(random.nextInt(InternshipConstants.CATEGORIES.size()));
            internship.setCategory(category);

            // 随机标签
            internship.setTags(Arrays.asList(
                    InternshipConstants.TAGS.get(random.nextInt(InternshipConstants.TAGS.size())),
                    InternshipConstants.TAGS.get(random.nextInt(InternshipConstants.TAGS.size()))
            ));

            internship.setStatus("active");
            internship.setViewCount(random.nextInt(1000));
            internship.setApplyCount(random.nextInt(100));
            internship.setCrawlTime(LocalDateTime.now());
            internship.setUpdateTime(LocalDateTime.now());

            internships.add(internship);
        }
        internshipRepository.saveAll(internships);

        log.info("模拟数据生成完成!");
    }
}
