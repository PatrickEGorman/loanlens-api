package com.loanlens.loanlens_api.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs the real service, with validation and transactions, against the local Postgres (start it
 * with {@code docker compose up -d}). Each test is rolled back.
 */
@SpringBootTest
@Transactional
class LoanApplicationServiceTest {

    @Autowired
    private LoanApplicationService service;

    @Autowired
    private EntityManager entityManager;

    private static NewLoanApplication details(String email) {
        return new NewLoanApplication("Test Applicant", email, new BigDecimal("8000.00"), 24,
                LoanPurpose.HOME_IMPROVEMENT);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void createSavesASubmittedApplication() {
        LoanApplication created = service.create(details("create@example.test"));
        flushAndClear();

        LoanApplication found = service.get(created.getId());
        assertThat(found.getStatus()).isEqualTo(LoanStatus.SUBMITTED);
        assertThat(found.getApplicantEmail()).isEqualTo("create@example.test");
        assertThat(found.getPurpose()).isEqualTo(LoanPurpose.HOME_IMPROVEMENT);
        assertThat(found.getAmount()).isEqualByComparingTo("8000.00");
    }

    @Test
    void createRejectsInvalidDetails() {
        NewLoanApplication invalid = new NewLoanApplication(" ", "not-an-email",
                new BigDecimal("-1"), 0, null);

        assertThatThrownBy(() -> service.create(invalid))
                .isInstanceOfSatisfying(ConstraintViolationException.class, e -> assertThat(
                        e.getConstraintViolations())
                        .extracting(v -> v.getPropertyPath().toString())
                        .containsExactlyInAnyOrder(
                                "create.details.applicantName",
                                "create.details.applicantEmail",
                                "create.details.amount",
                                "create.details.termMonths"));
    }

    @Test
    void createRejectsNull() {
        assertThatThrownBy(() -> service.create(null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void getThrowsWhenMissing() {
        assertThatThrownBy(() -> service.get(-1L))
                .isInstanceOf(LoanApplicationNotFoundException.class)
                .hasMessageContaining("-1");
    }

    @Test
    void listFiltersByStatusAndPages() {
        LoanApplication reviewed = service.create(details("list-review@example.test"));
        service.changeStatus(reviewed.getId(), LoanStatus.UNDER_REVIEW);
        service.create(details("list-a@example.test"));
        service.create(details("list-b@example.test"));
        flushAndClear();

        Page<LoanApplication> underReview = service.list(LoanStatus.UNDER_REVIEW, PageRequest.of(0, 50));
        assertThat(underReview.getContent())
                .extracting(LoanApplication::getApplicantEmail)
                .contains("list-review@example.test")
                .doesNotContain("list-a@example.test", "list-b@example.test");

        Page<LoanApplication> firstOfAll = service.list(null, PageRequest.of(0, 2));
        assertThat(firstOfAll.getContent()).hasSize(2);
        assertThat(firstOfAll.getTotalElements()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void changeStatusPersistsAnAllowedMove() {
        LoanApplication created = service.create(details("change@example.test"));

        service.changeStatus(created.getId(), LoanStatus.UNDER_REVIEW);
        flushAndClear();

        assertThat(service.get(created.getId()).getStatus()).isEqualTo(LoanStatus.UNDER_REVIEW);
    }

    @Test
    void changeStatusRejectsADisallowedMove() {
        LoanApplication created = service.create(details("skip@example.test"));

        assertThatThrownBy(() -> service.changeStatus(created.getId(), LoanStatus.APPROVED))
                .isInstanceOfSatisfying(InvalidStatusTransitionException.class, e -> {
                    assertThat(e.getFrom()).isEqualTo(LoanStatus.SUBMITTED);
                    assertThat(e.getTo()).isEqualTo(LoanStatus.APPROVED);
                });
    }

    @Test
    void changeStatusThrowsWhenMissing() {
        assertThatThrownBy(() -> service.changeStatus(-1L, LoanStatus.UNDER_REVIEW))
                .isInstanceOf(LoanApplicationNotFoundException.class);
    }
}
