package com.loanlens.loanlens_api.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Optimistic locking needs separate, committed transactions, so this class is deliberately not
 * {@code @Transactional}. It runs against the local Postgres and deletes what it creates.
 */
@SpringBootTest
class LoanApplicationConcurrencyTest {

    @Autowired
    private LoanApplicationService service;

    @Autowired
    private LoanApplicationRepository repository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long applicationId;

    @AfterEach
    void deleteApplication() {
        if (applicationId != null) {
            repository.deleteById(applicationId);
        }
    }

    private Long createApplication() {
        applicationId = service.create(new NewLoanApplication("Race Applicant", "race@example.test",
                new BigDecimal("5000.00"), 12, LoanPurpose.PERSONAL)).getId();
        return applicationId;
    }

    /** Changes the status in its own, separately committed transaction, like another request would. */
    private void changeStatusInAnotherTransaction(Long id, LoanStatus next) {
        EntityManager other = entityManagerFactory.createEntityManager();
        try {
            other.getTransaction().begin();
            other.find(LoanApplication.class, id).transitionTo(next);
            other.getTransaction().commit();
        } finally {
            other.close();
        }
    }

    @Test
    void versionIncrementsOnEachUpdate() {
        Long id = createApplication();
        assertThat(service.get(id).getVersion()).isZero();

        service.changeStatus(id, LoanStatus.UNDER_REVIEW);

        assertThat(service.get(id).getVersion()).isEqualTo(1);
    }

    @Test
    void concurrentStatusChangeFailsInsteadOfOverwriting() {
        Long id = createApplication();
        TransactionTemplate applicantRequest = new TransactionTemplate(transactionManager);

        // The applicant's request loads the application (version 0) and withdraws it. Before it
        // commits, a reviewer's request moves the same application to UNDER_REVIEW and commits.
        assertThatThrownBy(() -> applicantRequest.executeWithoutResult(status -> {
            service.changeStatus(id, LoanStatus.WITHDRAWN);
            changeStatusInAnotherTransaction(id, LoanStatus.UNDER_REVIEW);
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // The reviewer's change survives; the applicant's stale update was rejected.
        LoanApplication saved = service.get(id);
        assertThat(saved.getStatus()).isEqualTo(LoanStatus.UNDER_REVIEW);
        assertThat(saved.getVersion()).isEqualTo(1);
    }
}
