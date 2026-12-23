package com.loanlens.loanlens_api.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.loanlens.loanlens_api.loan.InvalidStatusTransitionException;
import com.loanlens.loanlens_api.loan.LoanApplication;
import com.loanlens.loanlens_api.loan.LoanApplicationNotFoundException;
import com.loanlens.loanlens_api.loan.LoanApplicationService;
import com.loanlens.loanlens_api.loan.LoanStatus;
import com.loanlens.loanlens_api.loan.NewLoanApplication;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Positive;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Exercises the handler through Spring MVC with a test-only controller; no database needed. */
class ApiExceptionHandlerTest {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    // ---- 400 ----

    @Test
    void invalidRequestBodyListsEachField() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("""
                        {"applicantName": "", "applicantEmail": "nope", "amount": -5, "termMonths": 12}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.errors[*].field")
                        .value(contains("amount", "applicantEmail", "applicantName")));
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON));
    }

    @Test
    void unknownEnumValueInBodyIsBadRequest() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("""
                        {"applicantName": "A", "applicantEmail": "a@example.test", "amount": 1,
                         "termMonths": 1, "purpose": "VACATION"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON));
    }

    @Test
    void invalidPathVariableIsBadRequest() throws Exception {
        mvc.perform(get("/test/param/-3"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    @Test
    void unknownEnumValueInQueryIsBadRequest() throws Exception {
        mvc.perform(get("/test/enum").param("status", "NOPE"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON));
    }

    @Test
    void serviceValidationUsesFieldNamesWithoutMethodPrefix() throws Exception {
        mvc.perform(get("/test/service-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(contains("applicantEmail", "termMonths")));
    }

    // ---- 404 ----

    @Test
    void notFound() throws Exception {
        mvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Loan application not found"))
                .andExpect(jsonPath("$.applicationId").value(42));
    }

    // ---- 409 ----

    @Test
    void invalidTransitionIsConflictWithAllowedStatuses() throws Exception {
        mvc.perform(get("/test/transition"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid status transition"))
                .andExpect(jsonPath("$.currentStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.requestedStatus").value("APPROVED"))
                .andExpect(jsonPath("$.allowedStatuses").value(contains("UNDER_REVIEW", "WITHDRAWN")));
    }

    @Test
    void optimisticLockIsConflictWithoutInternalDetails() throws Exception {
        mvc.perform(get("/test/optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Concurrent modification"))
                .andExpect(jsonPath("$.detail").value(not(containsString("LoanApplication"))));
    }

    @RestController
    static class ThrowingController {

        private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        @PostMapping("/test/body")
        void body(@Valid @RequestBody NewLoanApplication body) {
        }

        @GetMapping("/test/param/{id}")
        void param(@PathVariable @Positive Long id) {
        }

        @GetMapping("/test/enum")
        void enumParam(@RequestParam LoanStatus status) {
        }

        /** Produces the same violations the real @Validated service would. */
        @GetMapping("/test/service-violation")
        void serviceViolation() throws NoSuchMethodException {
            Method create = LoanApplicationService.class.getMethod("create", NewLoanApplication.class);
            NewLoanApplication invalid = new NewLoanApplication("Name", "bad-email", BigDecimal.TEN, 0, null);
            Set<ConstraintViolation<LoanApplicationService>> violations = validator.forExecutables()
                    .validateParameters(new LoanApplicationService(null), create, new Object[] {invalid});
            throw new ConstraintViolationException(violations);
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new LoanApplicationNotFoundException(42L);
        }

        @GetMapping("/test/transition")
        void transition() {
            throw new InvalidStatusTransitionException(7L, LoanStatus.SUBMITTED, LoanStatus.APPROVED);
        }

        @GetMapping("/test/optimistic-lock")
        void optimisticLock() {
            throw new ObjectOptimisticLockingFailureException(LoanApplication.class, 7L);
        }
    }
}
