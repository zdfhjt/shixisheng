package com.example.shixiseng.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Document(collection = "companies")
public class Company {
    
    @Id
    private String id;
    
    @Indexed(unique = true)
    private String companyId;
    
    @Indexed
    private String name;
    
    private String logo;
    private String description;
    private String website;
    
    // 公司信息
    @Indexed
    private String industry;
    private String scale;
    private String stage;
    private String location;
    
    // 公司标签
    private List<String> tags;
    
    // 统计信息
    private Integer jobCount;
    private Integer followerCount;
    
    // 评分
    private Double rating;
    private Integer reviewCount;
    
    // 时间戳
    private LocalDateTime crawlTime;
    private LocalDateTime updateTime;
}
