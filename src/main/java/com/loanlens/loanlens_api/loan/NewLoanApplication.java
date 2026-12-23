package com.loanlens.loanlens_api.loan;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * The details needed to create a loan application. The constraints match those on
 * {@link LoanApplication} and the table's CHECK constraints.
 */
public record NewLoanApplication(
        @NotBlank @Size(max = 200) String applicantName,
        @NotBlank @Email @Size(max = 320) String applicantEmail,
        @NotNull @Positive @Digits(integer = 13, fraction = 2) BigDecimal amount,
        @NotNull @Positive Integer termMonths,
        LoanPurpose purpose) {
}
