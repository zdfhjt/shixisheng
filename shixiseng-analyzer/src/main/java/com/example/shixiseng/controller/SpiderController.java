package com.example.shixiseng.controller;

import com.example.shixiseng.service.SpiderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/spider")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class SpiderController {

    private final SpiderService spiderService;

    @PostMapping("/start")
    public Mono<ResponseEntity<Map<String, Object>>> startCrawling() {
        // 在后台线程异步执行爬虫任务，立即返回响应
        spiderService.crawlInternships()
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(
                        null,
                        error -> System.err.println("爬虫任务失败: " + error.getMessage()),
                        () -> System.out.println("爬虫任务完成")
                );
        
        return Mono.just(ResponseEntity.ok(createResponse("爬虫任务已在后台启动", true)));
    }

    @PostMapping("/company/{companyId}")
    public Mono<ResponseEntity<Map<String, Object>>> crawlCompany(
            @PathVariable String companyId) {
        return spiderService.crawlCompanyDetails(companyId)
                .then(Mono.just(ResponseEntity.ok(
                        createResponse("公司详情爬取完成", true)
                )))
                .onErrorResume(e -> Mono.just(
                        ResponseEntity.internalServerError()
                                .body(createResponse("爬取失败: " + e.getMessage(), false))
                ));
    }

    @GetMapping("/analyze/detail")
    public ResponseEntity<Map<String, Object>> analyzeDetailPage(
            @RequestParam(defaultValue = "https://www.shixiseng.com/intern/inn_4zcwvw7ywjyj") String url) {
        return ResponseEntity.ok(spiderService.analyzePageStructure(url));
    }

    @GetMapping("/analyze/list")
    public ResponseEntity<Map<String, Object>> analyzeListPage(
            @RequestParam(defaultValue = "https://www.shixiseng.com/interns?page=1") String url) {
        return ResponseEntity.ok(spiderService.analyzeListPageStructure(url));
    }

    private Map<String, Object> createResponse(String message, boolean success) {
        Map<String, Object> response = new HashMap<>();
        response.put("message", message);
        response.put("success", success);
        return response;
    }
}
