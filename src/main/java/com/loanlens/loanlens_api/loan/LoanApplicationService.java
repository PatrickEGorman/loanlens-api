package com.loanlens.loanlens_api.loan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/**
 * Use cases for loan applications.
 *
 * <p>Arguments are validated before each method runs ({@code @Validated}); an invalid argument
 * throws {@link jakarta.validation.ConstraintViolationException}.
 */
@Service
@Validated
@Transactional(readOnly = true)
public class LoanApplicationService {

    private final LoanApplicationRepository repository;

    public LoanApplicationService(LoanApplicationRepository repository) {
        this.repository = repository;
    }

    /** Creates an application in status {@link LoanStatus#SUBMITTED}. */
    @Transactional
    public LoanApplication create(@NotNull @Valid NewLoanApplication details) {
        LoanApplication application = new LoanApplication(
                details.applicantName(),
                details.applicantEmail(),
                details.amount(),
                details.termMonths(),
                details.purpose());
        return repository.save(application);
    }

    /** @throws LoanApplicationNotFoundException if there is no application with this ID */
    public LoanApplication get(@NotNull Long id) {
        return repository.findById(id).orElseThrow(() -> new LoanApplicationNotFoundException(id));
    }

    /**
     * Lists applications one page at a time.
     *
     * @param status only applications in this status, or all applications if {@code null}
     */
    public Page<LoanApplication> list(LoanStatus status, @NotNull Pageable pageable) {
        return status == null
                ? repository.findAll(pageable)
                : repository.findByStatus(status, pageable);
    }

    /**
     * Moves an application to a new status.
     *
     * @throws LoanApplicationNotFoundException if there is no application with this ID
     * @throws InvalidStatusTransitionException if the current status doesn't allow the move
     */
    @Transactional
    public LoanApplication changeStatus(@NotNull Long id, @NotNull LoanStatus newStatus) {
        LoanApplication application = get(id);
        application.transitionTo(newStatus);
        // No save needed: the entity is managed, so the change is written when the transaction commits.
        return application;
    }
}
