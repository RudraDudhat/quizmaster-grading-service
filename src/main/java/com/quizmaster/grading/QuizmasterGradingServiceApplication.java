package com.quizmaster.grading;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Grading-service — the scoring engine.
 *
 * Owns ALL scoring logic (auto-grading of every question type + manual essay
 * grading). It holds no attempt data of its own: it consumes the submitted
 * event, grades against the snapshot carried in that event, and publishes the
 * graded event. attempt-service is the store of record and persists the
 * result off the graded event.
 */
@SpringBootApplication
@EnableFeignClients
public class QuizmasterGradingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuizmasterGradingServiceApplication.class, args);
    }
}
