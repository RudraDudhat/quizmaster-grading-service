package com.quizmaster.grading.messaging;

import com.quizmaster.grading.config.KafkaTopics;
import com.quizmaster.grading.event.AttemptGradedEvent;
import com.quizmaster.grading.event.EssayGradedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class GradingEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /** Local-dev escape hatch: set app.kafka.enabled=false to run without a broker. */
    @Value("${app.kafka.enabled:true}")
    private boolean kafkaEnabled;

    /** Keyed by attemptUuid so all events for one attempt keep ordering. */
    public void publishGraded(AttemptGradedEvent event) {
        if (!kafkaEnabled) {
            log.warn("Kafka disabled — skipping attempt.graded for attempt={}", event.getAttemptUuid());
            return;
        }
        kafkaTemplate.send(KafkaTopics.ATTEMPT_GRADED, event.getAttemptUuid(), event);
        log.info("Published attempt.graded for attempt={} marks={}/{}",
                event.getAttemptUuid(), event.getMarksObtained(), event.getTotalMarksPossible());
    }

    public void publishEssayGraded(EssayGradedEvent event) {
        if (!kafkaEnabled) {
            log.warn("Kafka disabled — skipping essay.graded for attempt={}", event.getAttemptUuid());
            return;
        }
        kafkaTemplate.send(KafkaTopics.ESSAY_GRADED, event.getAttemptUuid(), event);
        log.info("Published essay.graded for attempt={} question={} allDone={}",
                event.getAttemptUuid(), event.getQuestionUuid(), event.isAllEssaysGraded());
    }
}
