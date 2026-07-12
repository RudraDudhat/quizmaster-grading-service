package com.quizmaster.grading.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/** Body for an admin grading a single essay answer. */
@Data
public class GradeEssayRequest {

    @NotNull(message = "marksAwarded is required")
    @DecimalMin(value = "0.0", message = "marksAwarded cannot be negative")
    private BigDecimal marksAwarded;

    @NotNull(message = "isCorrect is required")
    private Boolean isCorrect;

    private String note;
}
