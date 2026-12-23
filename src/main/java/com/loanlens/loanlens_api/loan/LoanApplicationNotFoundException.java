package com.loanlens.loanlens_api.loan;

/** Thrown when no loan application has the requested ID. */
public class LoanApplicationNotFoundException extends RuntimeException {

    private final Long applicationId;

    public LoanApplicationNotFoundException(Long applicationId) {
        super("Loan application " + applicationId + " not found");
        this.applicationId = applicationId;
    }

    public Long getApplicationId() {
        return applicationId;
    }
}
