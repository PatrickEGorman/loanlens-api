package com.loanlens.loanlens_api.loan;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A loan application, mapped to the {@code loan_application} table.
 *
 * <p>The schema is owned by Flyway (V1 to V3). Column definitions and validation constraints here
 * mirror the table's types and CHECK constraints; Hibernate validates the mapping at startup.
 */
@Entity
@Table(name = "loan_application")
public class LoanApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 200)
    @Column(name = "applicant_name", nullable = false, length = 200)
    private String applicantName;

    @NotBlank
    @Email
    @Size(max = 320)
    @Column(name = "applicant_email", nullable = false, length = 320)
    private String applicantEmail;

    @NotNull
    @Positive
    @Digits(integer = 13, fraction = 2)
    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @NotNull
    @Positive
    @Column(name = "term_months", nullable = false)
    private Integer termMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", length = 30)
    private LoanPurpose purpose;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private LoanStatus status = LoanStatus.SUBMITTED;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Optimistic-locking version, managed by Hibernate: incremented on every update. Saving an
     * entity whose row has been updated by someone else since it was loaded fails with an
     * optimistic locking exception instead of overwriting their change.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /** For JPA only. */
    protected LoanApplication() {
    }

    public LoanApplication(String applicantName, String applicantEmail, BigDecimal amount,
            Integer termMonths, LoanPurpose purpose) {
        this.applicantName = applicantName;
        this.applicantEmail = applicantEmail;
        this.amount = amount;
        this.termMonths = termMonths;
        this.purpose = purpose;
    }

    /**
     * Moves the application to {@code next}.
     *
     * @throws InvalidStatusTransitionException if {@link LoanStatus#canTransitionTo} does not
     *     allow the move
     */
    public void transitionTo(LoanStatus next) {
        Objects.requireNonNull(next, "next");
        if (!status.canTransitionTo(next)) {
            throw new InvalidStatusTransitionException(id, status, next);
        }
        this.status = next;
    }

    public Long getId() {
        return id;
    }

    public String getApplicantName() {
        return applicantName;
    }

    public void setApplicantName(String applicantName) {
        this.applicantName = applicantName;
    }

    public String getApplicantEmail() {
        return applicantEmail;
    }

    public void setApplicantEmail(String applicantEmail) {
        this.applicantEmail = applicantEmail;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Integer getTermMonths() {
        return termMonths;
    }

    public void setTermMonths(Integer termMonths) {
        this.termMonths = termMonths;
    }

    public LoanPurpose getPurpose() {
        return purpose;
    }

    public void setPurpose(LoanPurpose purpose) {
        this.purpose = purpose;
    }

    /** Change the status with {@link #transitionTo(LoanStatus)}. */
    public LoanStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    // Equality by ID, the usual pattern for entities with generated IDs: a new, unsaved
    // entity is equal only to itself, and hashCode stays constant across persist.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LoanApplication other)) {
            return false;
        }
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
