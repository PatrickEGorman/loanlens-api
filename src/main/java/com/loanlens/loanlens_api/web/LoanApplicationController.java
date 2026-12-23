package com.loanlens.loanlens_api.web;

import com.loanlens.loanlens_api.loan.LoanApplication;
import com.loanlens.loanlens_api.loan.LoanApplicationService;
import com.loanlens.loanlens_api.loan.LoanStatus;
import com.loanlens.loanlens_api.loan.NewLoanApplication;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** REST endpoints for loan applications. Errors are turned into responses by {@link ApiExceptionHandler}. */
@RestController
@RequestMapping("/api/loan-applications")
public class LoanApplicationController {

    private final LoanApplicationService service;

    public LoanApplicationController(LoanApplicationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<LoanApplicationResponse> create(@Valid @RequestBody NewLoanApplication body) {
        LoanApplication created = service.create(body);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(LoanApplicationResponse.from(created));
    }

    @GetMapping("/{id}")
    public LoanApplicationResponse get(@PathVariable Long id) {
        return LoanApplicationResponse.from(service.get(id));
    }

    /**
     * Lists applications, newest first by default. Supports {@code page} (zero-based),
     * {@code size} and {@code sort} (for example {@code sort=amount,desc}), and an optional
     * {@code status} filter.
     */
    @GetMapping
    public PageResponse<LoanApplicationResponse> list(
            @RequestParam(required = false) LoanStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.from(service.list(status, pageable), LoanApplicationResponse::from);
    }

    @PatchMapping("/{id}/status")
    public LoanApplicationResponse changeStatus(@PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest body) {
        return LoanApplicationResponse.from(service.changeStatus(id, body.status()));
    }
}
