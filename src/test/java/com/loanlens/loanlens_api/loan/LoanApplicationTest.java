package com.loanlens.loanlens_api.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class LoanApplicationTest {

    private static LoanApplication newApplication() {
        return new LoanApplication("Ada Lovelace", "ada@example.com", new BigDecimal("25000.00"), 60,
                LoanPurpose.AUTO);
    }

    @Test
    void startsSubmitted() {
        assertThat(newApplication().getStatus()).isEqualTo(LoanStatus.SUBMITTED);
    }

    @Test
    void followsAllowedTransitions() {
        LoanApplication application = newApplication();

        application.transitionTo(LoanStatus.UNDER_REVIEW);
        application.transitionTo(LoanStatus.APPROVED);

        assertThat(application.getStatus()).isEqualTo(LoanStatus.APPROVED);
    }

    @Test
    void rejectsDisallowedTransitionAndKeepsStatus() {
        LoanApplication application = newApplication();

        assertThatThrownBy(() -> application.transitionTo(LoanStatus.APPROVED))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("SUBMITTED")
                .hasMessageContaining("APPROVED");
        assertThat(application.getStatus()).isEqualTo(LoanStatus.SUBMITTED);
    }
}
