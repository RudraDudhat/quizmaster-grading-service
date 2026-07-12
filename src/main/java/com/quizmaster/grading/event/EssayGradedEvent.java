package com.quizmaster.grading.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Published on {@code quiz.essay.graded} each time an admin grades a single
 * essay answer. notification-service consumes it to tell the student.
 * {@code allEssaysGraded} is true when this was the last pending essay for the
 * attempt (so a final "result ready" message can be sent).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EssayGradedEvent {

    private String attemptUuid;
    private Long studentUserId;
    private String studentEmail;
    private String quizTitle;
    private String questionUuid;
    private BigDecimal marksAwarded;
    private BigDecimal maxMarks;
    private Boolean isCorrect;
    private String note;
    private boolean allEssaysGraded;
}
