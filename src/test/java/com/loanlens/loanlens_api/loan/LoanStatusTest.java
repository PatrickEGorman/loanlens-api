package com.loanlens.loanlens_api.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LoanStatusTest {

    @Test
    void submittedCanGoToReviewOrBeWithdrawn() {
        assertThat(LoanStatus.SUBMITTED.allowedNextStatuses())
                .containsExactlyInAnyOrder(LoanStatus.UNDER_REVIEW, LoanStatus.WITHDRAWN);
    }

    @Test
    void underReviewCanBeDecidedOrWithdrawn() {
        assertThat(LoanStatus.UNDER_REVIEW.allowedNextStatuses())
                .containsExactlyInAnyOrder(LoanStatus.APPROVED, LoanStatus.REJECTED, LoanStatus.WITHDRAWN);
    }

    @ParameterizedTest
    @EnumSource(value = LoanStatus.class, names = {"APPROVED", "REJECTED", "WITHDRAWN"})
    void finalStatusesHaveNoNextStatus(LoanStatus status) {
        assertThat(status.isFinal()).isTrue();
        assertThat(status.allowedNextStatuses()).isEmpty();
    }

    @Test
    void cannotSkipReview() {
        assertThat(LoanStatus.SUBMITTED.canTransitionTo(LoanStatus.APPROVED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(LoanStatus.class)
    void cannotTransitionToItself(LoanStatus status) {
        assertThat(status.canTransitionTo(status)).isFalse();
    }

    @Test
    void allowedNextStatusesIsUnmodifiable() {
        assertThatThrownBy(() -> LoanStatus.SUBMITTED.allowedNextStatuses().add(LoanStatus.APPROVED))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
