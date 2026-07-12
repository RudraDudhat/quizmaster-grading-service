package com.quizmaster.grading.messaging;

import com.quizmaster.grading.config.KafkaTopics;
import com.quizmaster.grading.dto.GradingJob;
import com.quizmaster.grading.event.AttemptGradedEvent;
import com.quizmaster.grading.service.GradingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code quiz.attempt.submitted}, auto-grades the attempt, and
 * publishes {@code quiz.attempt.graded}. Everything needed to grade travels in
 * the event, so there is no callback to attempt-service on the hot path.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AttemptSubmittedListener {

    private final GradingService gradingService;
    private final GradingEventPublisher publisher;

    @KafkaListener(topics = KafkaTopics.ATTEMPT_SUBMITTED, groupId = "grading-service",
            autoStartup = "${app.kafka.enabled:true}")
    public void onAttemptSubmitted(GradingJob job) {
        log.info("Grading attempt {} ({} answers)", job.getAttemptUuid(),
                job.getAnswers() == null ? 0 : job.getAnswers().size());
        AttemptGradedEvent graded = gradingService.gradeAll(job);
        publisher.publishGraded(graded);
    }
}
