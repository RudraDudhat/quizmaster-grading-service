package com.quizmaster.grading.service;

import com.quizmaster.grading.client.AttemptServiceClient;
import com.quizmaster.grading.dto.GradeEssayRequest;
import com.quizmaster.grading.dto.GradingJob;
import com.quizmaster.grading.event.EssayGradedEvent;
import com.quizmaster.grading.messaging.GradingEventPublisher;
import com.quizmaster.grading.service.GradingService.EssayGradingResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Admin-initiated essay grading. Unlike auto-grading (event-driven), this is a
 * synchronous request, so it pulls the attempt's current state from
 * attempt-service, recomputes, and publishes the resulting events.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EssayGradingService {

    private final AttemptServiceClient attemptServiceClient;
    private final GradingService gradingService;
    private final GradingEventPublisher publisher;

    public void gradeEssay(String attemptUuid, String questionUuid,
            GradeEssayRequest req, Long adminUserId) {

        GradingJob job = attemptServiceClient.getGradingJob(attemptUuid);

        EssayGradingResult result = gradingService.gradeEssay(
                job, questionUuid, req.getMarksAwarded(), req.getIsCorrect(), req.getNote());

        // Persist the recomputed attempt via the same path as auto-grading.
        publisher.publishGraded(result.graded());

        // Notify the student of this specific essay grade (and, if it was the
        // last pending essay, that their final result is ready).
        publisher.publishEssayGraded(EssayGradedEvent.builder()
                .attemptUuid(attemptUuid)
                .studentUserId(job.getStudentUserId())
                .studentEmail(job.getStudentEmail())
                .quizTitle(job.getQuizTitle())
                .questionUuid(questionUuid)
                .marksAwarded(req.getMarksAwarded())
                .maxMarks(result.maxMarks())
                .isCorrect(req.getIsCorrect())
                .note(req.getNote())
                .allEssaysGraded(result.allEssaysGraded())
                .build());

        log.info("Admin {} graded essay {} on attempt {} (allDone={})",
                adminUserId, questionUuid, attemptUuid, result.allEssaysGraded());
    }
}
