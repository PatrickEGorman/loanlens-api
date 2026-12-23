package com.loanlens.loanlens_api.loan;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for {@link LoanApplication}. Spring Data generates the implementation, including
 * the queries for the derived {@code findBy...} methods from their names.
 */
public interface LoanApplicationRepository extends JpaRepository<LoanApplication, Long> {

    /** Uses the index on {@code status}. */
    List<LoanApplication> findByStatus(LoanStatus status);

    /** Uses the index on {@code applicant_email}. */
    List<LoanApplication> findByApplicantEmail(String applicantEmail);
}
