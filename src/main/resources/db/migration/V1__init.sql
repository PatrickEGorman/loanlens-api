CREATE TABLE loan_application (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    applicant_name  VARCHAR(200)   NOT NULL,
    applicant_email VARCHAR(320)   NOT NULL,
    amount          NUMERIC(15, 2) NOT NULL,
    term_months     INTEGER        NOT NULL,
    purpose         VARCHAR(500),
    status          VARCHAR(20)    NOT NULL DEFAULT 'SUBMITTED',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT chk_loan_application_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_loan_application_term_positive   CHECK (term_months > 0),
    CONSTRAINT chk_loan_application_status
        CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE INDEX idx_loan_application_status ON loan_application (status);
CREATE INDEX idx_loan_application_applicant_email ON loan_application (applicant_email);
