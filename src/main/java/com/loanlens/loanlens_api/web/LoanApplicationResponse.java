package com.loanlens.loanlens_api.web;

import com.loanlens.loanlens_api.loan.LoanApplication;
import com.loanlens.loanlens_api.loan.LoanPurpose;
import com.loanlens.loanlens_api.loan.LoanStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A loan application as returned by the API. Kept separate from the entity so the JSON shape
 * doesn't change when the persistence model does.
 *
 * @param allowedNextStatuses the statuses this application can move to next; empty once final
 * @param version increments on every change; can later back conditional requests (ETag / If-Match)
 */
public record LoanApplicationResponse(
        Long id,
        String applicantName,
        String applicantEmail,
        BigDecimal amount,
        Integer termMonths,
        LoanPurpose purpose,
        LoanStatus status,
        List<LoanStatus> allowedNextStatuses,
        Instant createdAt,
        Instant updatedAt,
        Long version) {

    public static LoanApplicationResponse from(LoanApplication application) {
        return new LoanApplicationResponse(
                application.getId(),
                application.getApplicantName(),
                application.getApplicantEmail(),
                application.getAmount(),
                application.getTermMonths(),
                application.getPurpose(),
                application.getStatus(),
                application.getStatus().allowedNextStatuses().stream().sorted().toList(),
                application.getCreatedAt(),
                application.getUpdatedAt(),
                application.getVersion());
    }
}
