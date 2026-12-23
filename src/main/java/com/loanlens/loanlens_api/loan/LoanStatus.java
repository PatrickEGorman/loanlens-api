package com.loanlens.loanlens_api.loan;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle status of a loan application.
 *
 * <p>The constant names are stored in the {@code loan_application.status} column and must match
 * its CHECK constraint.
 */
public enum LoanStatus {
    SUBMITTED,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    WITHDRAWN;

    /**
     * The statuses an application in this status may move to. Empty for final statuses.
     */
    public Set<LoanStatus> allowedNextStatuses() {
        // A switch rather than a constructor argument: enum constants can't refer to
        // constants declared after them while they are being constructed.
        EnumSet<LoanStatus> next = switch (this) {
            case SUBMITTED -> EnumSet.of(UNDER_REVIEW, WITHDRAWN);
            case UNDER_REVIEW -> EnumSet.of(APPROVED, REJECTED, WITHDRAWN);
            case APPROVED, REJECTED, WITHDRAWN -> EnumSet.noneOf(LoanStatus.class);
        };
        return Collections.unmodifiableSet(next);
    }

    public boolean canTransitionTo(LoanStatus target) {
        return allowedNextStatuses().contains(target);
    }

    /** Whether no further status changes are possible. */
    public boolean isFinal() {
        return allowedNextStatuses().isEmpty();
    }
}
