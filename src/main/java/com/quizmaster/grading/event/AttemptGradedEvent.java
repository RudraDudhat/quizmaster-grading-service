package com.quizmaster.grading.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Published on {@code quiz.attempt.graded} once grading (auto or essay) is
 * complete. attempt-service consumes it to persist the score; notification-
 * and analytics-service consume it for downstream work.
 *
 * Carries the full per-answer result set so attempt-service can apply it
 * idempotently regardless of whether this was a fresh auto-grade or an
 * essay-regrade.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttemptGradedEvent {

    private String attemptUuid;
    private String quizUuid;
    private Long studentUserId;
    private String studentEmail;
    private String quizTitle;
    private boolean autoSubmitted;

    // Facts about the attempt itself, carried through so read models
    // (analytics) can show them. Plain numbers on purpose: no date parsing
    // differences between services.
    private Integer attemptNumber;
    private Long timeTakenSeconds;
    private Long submittedAtEpochMs;
    // Anti-cheat signals recorded while the attempt was in progress.
    private Integer tabSwitchCount;
    private Boolean flaggedSuspicious;

    private BigDecimal marksObtained;
    private BigDecimal positiveMarks;
    private BigDecimal negativeMarksDeducted;
    private BigDecimal totalMarksPossible;
    private BigDecimal percentage;
    private Boolean isPassed;

    private int correctCount;
    private int wrongCount;
    private int skippedCount;
    private int pendingReviewCount;

    private List<AnswerResult> results;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnswerResult {
        private Long quizQuestionId;
        private Boolean isCorrect;      // null = essay still awaiting manual grade
        private BigDecimal marksAwarded;
    }
}
