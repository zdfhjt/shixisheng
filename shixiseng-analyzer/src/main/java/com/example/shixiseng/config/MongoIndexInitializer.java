package com.example.shixiseng.config;

import com.example.shixiseng.entity.Internship;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.TextIndexDefinition;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MongoIndexInitializer implements ApplicationRunner {

    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        log.info("初始化 MongoDB 索引...");

        // 全文索引：支持文本搜索
        TextIndexDefinition textIndex = new TextIndexDefinition.TextIndexDefinitionBuilder()
                .onField("title")
                .onField("companyInfo.name")
                .onField("description")
                .build();
        mongoTemplate.indexOps(Internship.class).ensureIndex(textIndex);

        // 复合索引：城市 + 分类（常用筛选组合）
        mongoTemplate.indexOps(Internship.class).ensureIndex(
                new Index().on("city", Sort.Direction.ASC).on("category", Sort.Direction.ASC)
        );

        // 薪资范围索引：优化薪资聚合查询
        mongoTemplate.indexOps(Internship.class).ensureIndex(
                new Index().on("salaryMin", Sort.Direction.ASC).on("salaryMax", Sort.Direction.ASC)
        );

        log.info("MongoDB 索引初始化完成");
    }
}
