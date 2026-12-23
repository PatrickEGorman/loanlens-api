-- purpose now holds a LoanPurpose enum name instead of free text. It stays optional.
ALTER TABLE loan_application
    ALTER COLUMN purpose TYPE VARCHAR(30);

ALTER TABLE loan_application
    ADD CONSTRAINT chk_loan_application_purpose
        CHECK (purpose IN ('HOME_PURCHASE', 'HOME_IMPROVEMENT', 'REFINANCE', 'DEBT_CONSOLIDATION',
                           'AUTO', 'EDUCATION', 'MEDICAL', 'BUSINESS', 'PERSONAL', 'OTHER'));
