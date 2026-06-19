package com.example.shixiseng;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ShixisengAnalyzerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ShixisengAnalyzerApplication.class, args);
    }
}
