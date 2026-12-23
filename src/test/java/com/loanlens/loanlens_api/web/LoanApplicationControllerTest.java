package com.loanlens.loanlens_api.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs requests through the whole app against the local Postgres (start it with
 * {@code docker compose up -d}). Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoanApplicationControllerTest {

    private static final String BASE = "/api/loan-applications";

    @Autowired
    private MockMvc mvc;

    private long create(String email) throws Exception {
        String body = mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"applicantName": "Test Applicant", "applicantEmail": "%s",
                         "amount": 15000.00, "termMonths": 48, "purpose": "AUTO"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void changeStatus(long id, String status) throws Exception {
        mvc.perform(patch(BASE + "/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"applicantName": "Ada Lovelace", "applicantEmail": "ada@example.test",
                         "amount": 25000.00, "termMonths": 60, "purpose": "HOME_IMPROVEMENT"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern("http://localhost" + BASE + "/\\d+")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.applicantName").value("Ada Lovelace"))
                .andExpect(jsonPath("$.amount").value(25000.00))
                .andExpect(jsonPath("$.purpose").value("HOME_IMPROVEMENT"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.allowedNextStatuses").value(contains("UNDER_REVIEW", "WITHDRAWN")))
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void createWithInvalidBodyReturns400() throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"applicantName": "", "applicantEmail": "ada@example.test", "termMonths": 60}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(contains("amount", "applicantName")));
    }

    @Test
    void getReturnsTheApplication() throws Exception {
        long id = create("get@example.test");

        mvc.perform(get(BASE + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.applicantEmail").value("get@example.test"));
    }

    @Test
    void getMissingReturns404() throws Exception {
        mvc.perform(get(BASE + "/999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.applicationId").value(999999999));
    }

    @Test
    void listFiltersByStatusAndPages() throws Exception {
        long reviewed = create("list-review@example.test");
        changeStatus(reviewed, "UNDER_REVIEW");
        create("list-a@example.test");
        create("list-b@example.test");

        mvc.perform(get(BASE).param("status", "UNDER_REVIEW").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status").value(everyItem(is("UNDER_REVIEW"))))
                .andExpect(jsonPath("$.content[*].applicantEmail").value(hasItem("list-review@example.test")));

        mvc.perform(get(BASE).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(greaterThanOrEqualTo(3)));
    }

    @Test
    void listWithUnknownSortPropertyReturns400() throws Exception {
        mvc.perform(get(BASE).param("sort", "nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("sort"));
    }

    @Test
    void listWithUnknownStatusReturns400() throws Exception {
        mvc.perform(get(BASE).param("status", "PENDING"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changeStatusReturnsTheUpdatedApplication() throws Exception {
        long id = create("patch@example.test");

        mvc.perform(patch(BASE + "/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"UNDER_REVIEW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.allowedNextStatuses")
                        .value(contains("APPROVED", "REJECTED", "WITHDRAWN")));
    }

    @Test
    void changeStatusToFinalStatusHasNoNextStatuses() throws Exception {
        long id = create("final@example.test");

        mvc.perform(patch(BASE + "/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"WITHDRAWN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedNextStatuses").value(empty()));
    }

    @Test
    void disallowedStatusChangeReturns409() throws Exception {
        long id = create("skip@example.test");

        mvc.perform(patch(BASE + "/" + id + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"APPROVED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.allowedStatuses").value(not(hasItem("APPROVED"))));
    }

    @Test
    void statusChangeWithoutStatusReturns400() throws Exception {
        long id = create("nostatus@example.test");

        mvc.perform(patch(BASE + "/" + id + "/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("status"));
    }
}
