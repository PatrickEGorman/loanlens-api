package com.loanlens.loanlens_api.loan;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * Runs against the local Postgres (start it with {@code docker compose up -d}) rather than an
 * embedded H2 database, because the Flyway migrations are written for Postgres. Each test runs in
 * a transaction that is rolled back, so no rows are left behind.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LoanApplicationRepositoryTest {

    @Autowired
    private LoanApplicationRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private static LoanApplication application(String email, LoanPurpose purpose) {
        return new LoanApplication("Test Applicant", email, new BigDecimal("12500.50"), 36, purpose);
    }

    @Test
    void savesAndReadsBackAllColumns() {
        LoanApplication saved = repository.save(application("save@example.test", LoanPurpose.EDUCATION));
        entityManager.flush();
        entityManager.clear(); // force the read to come from the database, not the cache

        LoanApplication found = repository.findById(saved.getId()).orElseThrow();

        assertThat(found.getId()).isNotNull();
        assertThat(found.getApplicantName()).isEqualTo("Test Applicant");
        assertThat(found.getApplicantEmail()).isEqualTo("save@example.test");
        assertThat(found.getAmount()).isEqualByComparingTo("12500.50");
        assertThat(found.getTermMonths()).isEqualTo(36);
        assertThat(found.getPurpose()).isEqualTo(LoanPurpose.EDUCATION);
        assertThat(found.getStatus()).isEqualTo(LoanStatus.SUBMITTED);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    void persistsStatusChanges() {
        LoanApplication saved = repository.save(application("status@example.test", null));
        saved.transitionTo(LoanStatus.UNDER_REVIEW);
        entityManager.flush();
        entityManager.clear();

        assertThat(repository.findById(saved.getId()).orElseThrow().getStatus())
                .isEqualTo(LoanStatus.UNDER_REVIEW);
    }

    @Test
    void findsByStatus() {
        LoanApplication reviewed = application("review@example.test", LoanPurpose.AUTO);
        reviewed.transitionTo(LoanStatus.UNDER_REVIEW);
        repository.save(reviewed);
        repository.save(application("submitted@example.test", LoanPurpose.AUTO));
        entityManager.flush();

        assertThat(repository.findByStatus(LoanStatus.UNDER_REVIEW))
                .extracting(LoanApplication::getApplicantEmail)
                .contains("review@example.test")
                .doesNotContain("submitted@example.test");
    }

    @Test
    void findsByApplicantEmail() {
        repository.save(application("find-me@example.test", LoanPurpose.MEDICAL));
        repository.save(application("someone-else@example.test", LoanPurpose.MEDICAL));
        entityManager.flush();

        assertThat(repository.findByApplicantEmail("find-me@example.test"))
                .singleElement()
                .extracting(LoanApplication::getPurpose)
                .isEqualTo(LoanPurpose.MEDICAL);
    }
}
