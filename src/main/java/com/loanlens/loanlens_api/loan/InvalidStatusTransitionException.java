package com.loanlens.loanlens_api.loan;

/** Thrown when a loan application is asked to move to a status its current status doesn't allow. */
public class InvalidStatusTransitionException extends IllegalStateException {

    private final Long applicationId;
    private final LoanStatus from;
    private final LoanStatus to;

    public InvalidStatusTransitionException(Long applicationId, LoanStatus from, LoanStatus to) {
        super("Cannot move loan application " + applicationId + " from " + from + " to " + to
                + "; allowed: " + from.allowedNextStatuses());
        this.applicationId = applicationId;
        this.from = from;
        this.to = to;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public LoanStatus getFrom() {
        return from;
    }

    public LoanStatus getTo() {
        return to;
    }
}
