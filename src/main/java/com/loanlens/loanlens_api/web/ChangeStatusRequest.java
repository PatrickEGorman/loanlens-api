package com.loanlens.loanlens_api.web;

import com.loanlens.loanlens_api.loan.LoanStatus;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PATCH /api/loan-applications/{id}/status}. */
public record ChangeStatusRequest(@NotNull LoanStatus status) {
}
