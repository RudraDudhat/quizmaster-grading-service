package com.quizmaster.grading.config;

/** Canonical Kafka topic names shared across the QuizMaster event bus. */
public final class KafkaTopics {

    private KafkaTopics() {}

    /** attempt-service → grading-service: an attempt is ready to be graded. */
    public static final String ATTEMPT_SUBMITTED = "quiz.attempt.submitted";

    /** grading-service → attempt / notification / analytics: grading finished. */
    public static final String ATTEMPT_GRADED = "quiz.attempt.graded";

    /** grading-service → notification: a single essay was manually graded. */
    public static final String ESSAY_GRADED = "quiz.essay.graded";
}
