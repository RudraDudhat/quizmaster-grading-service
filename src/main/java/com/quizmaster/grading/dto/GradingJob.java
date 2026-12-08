package com.quizmaster.grading.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the grading engine needs to score one attempt, with no callback
 * to any other service.
 *
 * Carried as the body of the {@code quiz.attempt.submitted} Kafka event, and
 * ALSO returned by attempt-service's internal grading-job endpoint when an
 * admin manually grades an essay (in which case the answers already carry
 * their previously-computed marks so totals can be recomputed).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GradingJob {

    private String attemptUuid;
    private String quizUuid;
    private Long studentUserId;
    private String studentEmail;
    private String quizTitle;
    private BigDecimal passMarks;
    private BigDecimal totalMarksPossible;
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

    private List<JobQuestion> questions;
    private List<JobAnswer> answers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobQuestion {
        private Long quizQuestionId;
        private String questionUuid;
        private String questionType;
        private BigDecimal marks;
        private BigDecimal negativeMarks;
        private BigDecimal hintMarkDeduction;
        private List<JobOption> options;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobOption {
        private String uuid;
        private String optionText;
        private Integer optionOrder;
        private Boolean isCorrect;
        private String matchPairKey;
        private String matchPairVal;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobAnswer {
        private Long quizQuestionId;
        private String questionUuid;
        private String questionType;
        private String selectedOptionIds;   // JSON array of option UUID strings
        private String textAnswer;
        private String orderedOptionIds;     // JSON array of option UUID strings
        private String matchPairs;           // JSON object
        private Boolean booleanAnswer;
        private Boolean hintUsed;
        private Boolean isSkipped;
        // Present only for an essay-regrade job (already-graded answers) — null
        // for a fresh auto-grade job.
        private BigDecimal marksAwarded;
        private Boolean isCorrect;
    }
}
