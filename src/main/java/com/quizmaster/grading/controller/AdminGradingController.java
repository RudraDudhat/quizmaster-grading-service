package com.quizmaster.grading.controller;

import com.quizmaster.grading.dto.ApiResponse;
import com.quizmaster.grading.dto.GradeEssayRequest;
import com.quizmaster.grading.service.EssayGradingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin essay-grading API. The pending-review queue and read-only review stay
 * in attempt-service (it owns the answer rows); only the grade WRITE lives
 * here, because grading recomputes the score and emits the graded events.
 */
@RestController
@RequestMapping("/api/v1/admin/grading")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminGradingController {

    private final EssayGradingService essayGradingService;

    @PostMapping("/attempts/{attemptUuid}/questions/{questionUuid}")
    public ResponseEntity<ApiResponse<Void>> gradeEssay(
            @RequestHeader("X-User-Id") Long adminUserId,
            @PathVariable String attemptUuid,
            @PathVariable String questionUuid,
            @Valid @RequestBody GradeEssayRequest request) {
        essayGradingService.gradeEssay(attemptUuid, questionUuid, request, adminUserId);
        return ResponseEntity.accepted()
                .body(ApiResponse.success("Essay graded; result is being finalised"));
    }
}
