package com.example.shixiseng.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Document(collection = "internships")
public class Internship {

    @Id
    private String id;

    // 职位信息
    @Indexed
    private String jobId;
    private String title;
    private String description;
    private List<String> requirements;

    // 公司信息（嵌入式子文档）
    private CompanyInfo companyInfo;

    // 工作地点
    @Indexed
    private String city;
    private String district;
    private String address;

    // 薪资福利
    private String salary;
    private Integer salaryMin;
    private Integer salaryMax;
    private List<String> benefits;

    // 工作信息
    private Integer workDaysPerWeek;
    private Integer internshipMonths;
    private String degreeRequired;

    // 分类标签
    @Indexed
    private List<String> tags;
    @Indexed
    private String category;

    // 职位状态
    @Indexed
    private String status;

    // 统计数据
    private Integer viewCount;
    private Integer applyCount;

    // 时间戳
    private LocalDateTime publishTime;
    private LocalDateTime deadline;
    private LocalDateTime crawlTime;
    private LocalDateTime updateTime;

    // ========== 便捷访问方法（保持 API 兼容）==========

    public String getCompanyName() {
        return companyInfo != null ? companyInfo.getName() : null;
    }

    public void setCompanyName(String name) {
        if (companyInfo == null) companyInfo = new CompanyInfo();
        companyInfo.setName(name);
    }

    public String getCompanyLogo() {
        return companyInfo != null ? companyInfo.getLogo() : null;
    }

    public void setCompanyLogo(String logo) {
        if (companyInfo == null) companyInfo = new CompanyInfo();
        companyInfo.setLogo(logo);
    }

    public String getCompanyIndustry() {
        return companyInfo != null ? companyInfo.getIndustry() : null;
    }

    public void setCompanyIndustry(String industry) {
        if (companyInfo == null) companyInfo = new CompanyInfo();
        companyInfo.setIndustry(industry);
    }

    public String getCompanyScale() {
        return companyInfo != null ? companyInfo.getScale() : null;
    }

    public void setCompanyScale(String scale) {
        if (companyInfo == null) companyInfo = new CompanyInfo();
        companyInfo.setScale(scale);
    }

    public String getCompanyStage() {
        return companyInfo != null ? companyInfo.getStage() : null;
    }

    public void setCompanyStage(String stage) {
        if (companyInfo == null) companyInfo = new CompanyInfo();
        companyInfo.setStage(stage);
    }
}
