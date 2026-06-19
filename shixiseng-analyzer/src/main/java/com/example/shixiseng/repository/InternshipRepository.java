package com.example.shixiseng.repository;

import com.example.shixiseng.entity.Internship;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InternshipRepository extends MongoRepository<Internship, String> {

    Optional<Internship> findByJobId(String jobId);

    @Query("{ 'companyInfo.name': ?0 }")
    List<Internship> findByCompanyName(String companyName);

    Page<Internship> findByCity(String city, Pageable pageable);

    Page<Internship> findByCategory(String category, Pageable pageable);

    @Query("{ 'tags': { $in: ?0 } }")
    Page<Internship> findByTagsIn(List<String> tags, Pageable pageable);

    @Query("{ 'salaryMin': { $gte: ?0 }, 'salaryMax': { $lte: ?1 } }")
    List<Internship> findBySalaryRange(Integer minSalary, Integer maxSalary);

    List<Internship> findByCrawlTimeAfter(LocalDateTime time);

    // ========== 已有聚合方法 ==========

    @Aggregation(pipeline = {
            "{ $group: { _id: '$city', count: { $sum: 1 } } }",
            "{ $sort: { count: -1 } }"
    })
    List<AggregationResult> countByCity();

    @Aggregation(pipeline = {
            "{ $group: { _id: '$category', count: { $sum: 1 } } }",
            "{ $sort: { count: -1 } }"
    })
    List<AggregationResult> countByCategory();

    @Aggregation(pipeline = {
            "{ $match: { salaryMin: { $exists: true }, salaryMax: { $exists: true } } }",
            "{ $group: { _id: null, avgMin: { $avg: '$salaryMin' }, avgMax: { $avg: '$salaryMax' } } }"
    })
    AggregationResult calculateAverageSalary();

    // ========== 新增聚合方法 ==========

    @Aggregation(pipeline = {
            "{ $match: { salaryMin: { $ne: null }, city: { $ne: null } } }",
            "{ $project: { city: 1, avgSalary: { $avg: ['$salaryMin', { $ifNull: ['$salaryMax', '$salaryMin'] }] } } }",
            "{ $group: { _id: '$city', avg: { $avg: '$avgSalary' } } }",
            "{ $sort: { avg: -1 } }"
    })
    List<AggregationResult> avgSalaryByCity();

    @Aggregation(pipeline = {
            "{ $match: { salaryMin: { $ne: null } } }",
            "{ $project: { avgSalary: { $avg: ['$salaryMin', { $ifNull: ['$salaryMax', '$salaryMin'] }] } } }",
            "{ $group: { _id: null, avg: { $avg: '$avgSalary' }, min: { $min: '$avgSalary' }, max: { $max: '$avgSalary' } } }"
    })
    AggregationResult calculateSalaryStats();

    @Aggregation(pipeline = {
            "{ $match: { salaryMin: { $ne: null } } }",
            "{ $project: { avgSalary: { $avg: ['$salaryMin', { $ifNull: ['$salaryMax', '$salaryMin'] }] } } }",
            "{ $sort: { avgSalary: 1 } }"
    })
    List<AggregationResult> sortedSalaries();

    @Aggregation(pipeline = {
            "{ $match: { tags: { $ne: null, $not: { $size: 0 } } } }",
            "{ $unwind: '$tags' }",
            "{ $group: { _id: '$tags', count: { $sum: 1 } } }",
            "{ $sort: { count: -1 } }",
            "{ $limit: 15 }"
    })
    List<AggregationResult> countByTag();

    @Aggregation(pipeline = {
            "{ $match: { workDaysPerWeek: { $ne: null } } }",
            "{ $group: { _id: '$workDaysPerWeek', count: { $sum: 1 } } }",
            "{ $sort: { _id: 1 } }"
    })
    List<NumericAggregationResult> countByWorkDays();

    @Aggregation(pipeline = {
            "{ $match: { internshipMonths: { $ne: null } } }",
            "{ $group: { _id: '$internshipMonths', count: { $sum: 1 } } }",
            "{ $sort: { _id: 1 } }"
    })
    List<NumericAggregationResult> countByInternshipMonths();

    @Aggregation(pipeline = {
            "{ $match: { salaryMin: { $ne: null }, salaryMax: { $ne: null } } }",
            "{ $project: { midSalary: { $avg: ['$salaryMin', '$salaryMax'] } } }",
            "{ $group: { _id: null, avg: { $avg: '$midSalary' } } }"
    })
    AggregationResult averageSalaryOverall();

    @Aggregation(pipeline = {
            "{ $match: { 'companyInfo.name': { $ne: null, $ne: '' } } }",
            "{ $group: { _id: '$companyInfo.name', jobCount: { $sum: 1 }, " +
            "  firstIndustry: { $first: '$companyInfo.industry' }, " +
            "  firstScale: { $first: '$companyInfo.scale' }, " +
            "  firstStage: { $first: '$companyInfo.stage' }, " +
            "  firstCity: { $first: '$city' } } }"
    })
    List<CompanyAggregationResult> groupInternshipsByCompany();
}
