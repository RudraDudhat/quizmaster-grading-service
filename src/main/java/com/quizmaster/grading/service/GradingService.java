package com.quizmaster.grading.service;

import com.quizmaster.grading.dto.GradingJob;
import com.quizmaster.grading.dto.GradingJob.JobAnswer;
import com.quizmaster.grading.dto.GradingJob.JobOption;
import com.quizmaster.grading.dto.GradingJob.JobQuestion;
import com.quizmaster.grading.enums.QuestionType;
import com.quizmaster.grading.event.AttemptGradedEvent;
import com.quizmaster.grading.event.AttemptGradedEvent.AnswerResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * The scoring engine. Pure functions over a {@link GradingJob} — no database,
 * no calls back to attempt-service. All auto-grading logic that used to live
 * in attempt-service now lives here.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GradingService {

    private final ObjectMapper objectMapper;

    // ═══════════════════════════════════════════════════════
    // ENTRY POINTS
    // ═══════════════════════════════════════════════════════

    /** Fresh auto-grade of every answer in the job. */
    public AttemptGradedEvent gradeAll(GradingJob job) {
        Map<Long, JobQuestion> qMap = questionsById(job);
        List<Graded> graded = new ArrayList<>();

        for (JobAnswer answer : safe(job.getAnswers())) {
            JobQuestion q = qMap.get(answer.getQuizQuestionId());
            graded.add(gradeOne(answer, q));
        }
        return toEvent(job, graded);
    }

    /**
     * Apply an admin's manual mark to a single essay answer and recompute the
     * attempt totals, keeping every other answer's already-computed mark.
     */
    public EssayGradingResult gradeEssay(GradingJob job, String questionUuid,
                                         BigDecimal awardedRequested, Boolean isCorrect, String note) {

        Map<Long, JobQuestion> qMap = questionsById(job);
        BigDecimal maxMarks = BigDecimal.ZERO;
        List<Graded> graded = new ArrayList<>();
        boolean targetFound = false;

        for (JobAnswer answer : safe(job.getAnswers())) {
            boolean isTarget = questionUuid.equals(answer.getQuestionUuid());
            if (isTarget) {
                targetFound = true;
                JobQuestion q = qMap.get(answer.getQuizQuestionId());
                maxMarks = q != null ? nz(q.getMarks()) : BigDecimal.ZERO;
                BigDecimal awarded = nz(awardedRequested);
                if (awarded.compareTo(maxMarks) > 0) awarded = maxMarks;
                graded.add(new Graded(answer.getQuizQuestionId(), isCorrect, awarded,
                        Boolean.TRUE.equals(answer.getIsSkipped())));
            } else {
                // Preserve the existing grade carried in the job.
                graded.add(new Graded(answer.getQuizQuestionId(), answer.getIsCorrect(),
                        nz(answer.getMarksAwarded()), Boolean.TRUE.equals(answer.getIsSkipped())));
            }
        }

        if (!targetFound) {
            throw new IllegalArgumentException("Answer not found for that question");
        }

        AttemptGradedEvent event = toEvent(job, graded);
        return new EssayGradingResult(event, maxMarks, event.getPendingReviewCount() == 0);
    }

    // ═══════════════════════════════════════════════════════
    // PER-ANSWER GRADING
    // ═══════════════════════════════════════════════════════

    private Graded gradeOne(JobAnswer answer, JobQuestion q) {
        Long qqId = answer.getQuizQuestionId();

        if (Boolean.TRUE.equals(answer.getIsSkipped())) {
            return new Graded(qqId, false, BigDecimal.ZERO, true);
        }
        if (q == null) {
            return new Graded(qqId, false, BigDecimal.ZERO, false);
        }

        QuestionType type = QuestionType.valueOf(q.getQuestionType());

        // Essays cannot be auto-graded — leave isCorrect null / 0 marks, never
        // deduct negative marks while awaiting manual review.
        if (type == QuestionType.ESSAY) {
            return new Graded(qqId, null, BigDecimal.ZERO, false);
        }

        boolean correct = evaluate(answer, q, type);
        BigDecimal marks;
        if (correct) {
            marks = nz(q.getMarks());
            if (Boolean.TRUE.equals(answer.getHintUsed()) && q.getHintMarkDeduction() != null) {
                marks = marks.subtract(q.getHintMarkDeduction());
                if (marks.compareTo(BigDecimal.ZERO) < 0) marks = BigDecimal.ZERO;
            }
        } else {
            marks = nz(q.getNegativeMarks()).negate();
        }
        return new Graded(qqId, correct, marks, false);
    }

    private boolean evaluate(JobAnswer a, JobQuestion q, QuestionType type) {
        return switch (type) {
            case MCQ_SINGLE -> singleChoice(a, q);
            case MCQ_MULTI -> multiChoice(a, q);
            case TRUE_FALSE -> trueFalse(a, q);
            case SHORT_ANSWER -> shortAnswer(a, q);
            case FILL_IN_THE_BLANK -> fillInBlank(a, q);
            case ORDERING -> ordering(a, q);
            case MATCH_THE_FOLLOWING -> matching(a, q);
            case CODE_SNIPPET, IMAGE_BASED -> singleChoice(a, q);
            case ESSAY -> false;
        };
    }

    private boolean singleChoice(JobAnswer a, JobQuestion q) {
        List<String> ids = parseJsonStringList(a.getSelectedOptionIds());
        if (ids == null || ids.size() != 1) return false;
        String selected = ids.get(0);
        return options(q).stream()
                .anyMatch(o -> selected.equals(o.getUuid()) && Boolean.TRUE.equals(o.getIsCorrect()));
    }

    private boolean multiChoice(JobAnswer a, JobQuestion q) {
        List<String> ids = parseJsonStringList(a.getSelectedOptionIds());
        if (ids == null) return false;
        Set<String> selected = new HashSet<>(ids);
        Set<String> correct = options(q).stream()
                .filter(o -> Boolean.TRUE.equals(o.getIsCorrect()))
                .map(JobOption::getUuid)
                .collect(Collectors.toSet());
        return selected.equals(correct);
    }

    private boolean trueFalse(JobAnswer a, JobQuestion q) {
        List<String> selected = parseJsonStringList(a.getSelectedOptionIds());
        if (selected != null && selected.size() == 1) {
            String picked = selected.get(0);
            return options(q).stream()
                    .anyMatch(o -> picked.equals(o.getUuid()) && Boolean.TRUE.equals(o.getIsCorrect()));
        }
        if (a.getBooleanAnswer() == null) return false;
        Optional<JobOption> correctOption = options(q).stream()
                .filter(o -> Boolean.TRUE.equals(o.getIsCorrect()))
                .findFirst();
        if (correctOption.isEmpty()) return false;
        String correctText = correctOption.get().getOptionText().trim().toLowerCase();
        boolean expectedTrue = correctText.equals("true") || correctText.equals("yes")
                || correctText.equals("t") || correctText.equals("1");
        return a.getBooleanAnswer() == expectedTrue;
    }

    private boolean shortAnswer(JobAnswer a, JobQuestion q) {
        if (a.getTextAnswer() == null || a.getTextAnswer().isBlank()) return false;
        String studentAnswer = a.getTextAnswer().trim().toLowerCase();
        return options(q).stream()
                .filter(o -> Boolean.TRUE.equals(o.getIsCorrect()))
                .anyMatch(o -> studentAnswer.contains(o.getOptionText().trim().toLowerCase()));
    }

    private boolean fillInBlank(JobAnswer a, JobQuestion q) {
        if (a.getTextAnswer() == null || a.getTextAnswer().isBlank()) return false;
        String studentAnswer = a.getTextAnswer().trim().toLowerCase();
        List<JobOption> correct = options(q).stream()
                .filter(o -> Boolean.TRUE.equals(o.getIsCorrect()))
                .collect(Collectors.toList());
        if (correct.isEmpty()) return false;
        return correct.stream()
                .allMatch(o -> studentAnswer.contains(o.getOptionText().trim().toLowerCase()));
    }

    private boolean ordering(JobAnswer a, JobQuestion q) {
        List<String> ids = parseJsonStringList(a.getOrderedOptionIds());
        if (ids == null) return false;
        List<String> correctOrder = options(q).stream()
                .sorted(Comparator.comparingInt(o -> o.getOptionOrder() == null ? 0 : o.getOptionOrder()))
                .map(JobOption::getUuid)
                .collect(Collectors.toList());
        return ids.equals(correctOrder);
    }

    private boolean matching(JobAnswer a, JobQuestion q) {
        Map<String, String> studentPairs = parseJsonStringMap(a.getMatchPairs());
        if (studentPairs == null || studentPairs.isEmpty()) return false;
        Map<String, String> correctPairs = new HashMap<>();
        for (JobOption opt : options(q)) {
            if (opt.getMatchPairKey() != null && opt.getMatchPairVal() != null) {
                correctPairs.put(opt.getMatchPairKey(), opt.getMatchPairVal());
            }
        }
        if (studentPairs.size() != correctPairs.size()) return false;
        for (Map.Entry<String, String> e : correctPairs.entrySet()) {
            String v = studentPairs.get(e.getKey());
            if (v == null || !v.equals(e.getValue())) return false;
        }
        return true;
    }

    // ═══════════════════════════════════════════════════════
    // AGGREGATION
    // ═══════════════════════════════════════════════════════

    private AttemptGradedEvent toEvent(GradingJob job, List<Graded> graded) {
        BigDecimal positive = BigDecimal.ZERO;
        BigDecimal negative = BigDecimal.ZERO;
        int correct = 0, skipped = 0, pending = 0;

        List<AnswerResult> results = new ArrayList<>();
        for (Graded g : graded) {
            BigDecimal m = g.marks == null ? BigDecimal.ZERO : g.marks;
            if (m.compareTo(BigDecimal.ZERO) >= 0) positive = positive.add(m);
            else negative = negative.add(m.abs());

            if (g.skipped) skipped++;
            else if (g.isCorrect == null) pending++;
            else if (Boolean.TRUE.equals(g.isCorrect)) correct++;

            results.add(AnswerResult.builder()
                    .quizQuestionId(g.quizQuestionId)
                    .isCorrect(g.isCorrect)
                    .marksAwarded(m)
                    .build());
        }
        int wrong = graded.size() - correct - skipped - pending;

        BigDecimal net = positive.subtract(negative);
        if (net.compareTo(BigDecimal.ZERO) < 0) net = BigDecimal.ZERO;

        BigDecimal total = nz(job.getTotalMarksPossible());
        BigDecimal percentage = BigDecimal.ZERO;
        boolean passed = false;
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            percentage = net.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP);
            passed = net.compareTo(nz(job.getPassMarks())) >= 0;
        }

        // While any essay is still awaiting manual grading the score is only
        // provisional (essays count as 0), so don't claim pass/fail yet.
        // isPassed is set once the last essay is graded (pending == 0).
        Boolean isPassed = pending == 0 ? passed : null;

        return AttemptGradedEvent.builder()
                .attemptUuid(job.getAttemptUuid())
                .quizUuid(job.getQuizUuid())
                .studentUserId(job.getStudentUserId())
                .studentEmail(job.getStudentEmail())
                .quizTitle(job.getQuizTitle())
                .autoSubmitted(job.isAutoSubmitted())
                .attemptNumber(job.getAttemptNumber())
                .timeTakenSeconds(job.getTimeTakenSeconds())
                .submittedAtEpochMs(job.getSubmittedAtEpochMs())
                .tabSwitchCount(job.getTabSwitchCount())
                .flaggedSuspicious(job.getFlaggedSuspicious())
                .marksObtained(net)
                .positiveMarks(positive)
                .negativeMarksDeducted(negative)
                .totalMarksPossible(total)
                .percentage(percentage)
                .isPassed(isPassed)
                .correctCount(correct)
                .wrongCount(wrong)
                .skippedCount(skipped)
                .pendingReviewCount(pending)
                .results(results)
                .build();
    }

    // ═══════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════

    private Map<Long, JobQuestion> questionsById(GradingJob job) {
        return safe(job.getQuestions()).stream()
                .collect(Collectors.toMap(JobQuestion::getQuizQuestionId, q -> q, (x, y) -> x));
    }

    private static List<JobOption> options(JobQuestion q) {
        return q.getOptions() == null ? List.of() : q.getOptions();
    }

    private static <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private List<String> parseJsonStringList(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, String> parseJsonStringMap(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructMapType(Map.class, String.class, String.class));
        } catch (Exception e) {
            return null;
        }
    }

    // ─── small carriers ─────────────────────────────────

    private record Graded(Long quizQuestionId, Boolean isCorrect, BigDecimal marks, boolean skipped) {}

    public record EssayGradingResult(AttemptGradedEvent graded, BigDecimal maxMarks, boolean allEssaysGraded) {}
}
