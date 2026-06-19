package com.example.shixiseng.repository;

import com.example.shixiseng.entity.Company;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRepository extends MongoRepository<Company, String> {

    Optional<Company> findByCompanyId(String companyId);

    Optional<Company> findByName(String name);

    List<Company> findByIndustry(String industry);

    @Aggregation(pipeline = {
            "{ $group: { _id: '$industry', count: { $sum: 1 } } }",
            "{ $sort: { count: -1 } }"
    })
    List<AggregationResult> countByIndustry();

    @Aggregation(pipeline = {
            "{ $group: { _id: '$scale', count: { $sum: 1 } } }",
            "{ $sort: { count: -1 } }"
    })
    List<AggregationResult> countByScale();
}
