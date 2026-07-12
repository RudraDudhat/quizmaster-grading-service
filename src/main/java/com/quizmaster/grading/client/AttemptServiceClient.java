package com.quizmaster.grading.client;

import com.quizmaster.grading.dto.GradingJob;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Internal API of attempt-service. Used only for the admin essay-grading flow,
 * which needs the attempt's current answers (with their already-computed
 * marks) and the quiz snapshot to recompute totals. Auto-grading never calls
 * this — that data arrives in the Kafka event.
 */
@FeignClient(name = "quizmaster-attempt-service", path = "/api/internal")
public interface AttemptServiceClient {

    @GetMapping("/attempts/{attemptUuid}/grading-job")
    GradingJob getGradingJob(@PathVariable("attemptUuid") String attemptUuid);
}
